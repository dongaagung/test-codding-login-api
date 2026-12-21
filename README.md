# Login & Registration API

Email + password registration and login, built with Java 17 and Spring Boot 4.1.
Accounts are stored in an in-memory H2 database, and passwords are hashed with BCrypt.

## Requirements

- Java 17 or later
- No Maven install and no database setup needed: the Maven wrapper and the in-memory H2 database come with the project.

## Run

```bash
./mvnw spring-boot:run     # starts on http://localhost:8080
./mvnw test                # runs the integration tests
```

Data is kept only while the application runs. A restart starts with an empty database.

## API

Both endpoints take `application/x-www-form-urlencoded`. They also accept `application/json` with the same fields.
A success returns plain text. An error returns an RFC 9457 problem detail (`application/problem+json`).

```bash
curl -i -X POST localhost:8080/register -d email=test@example.com -d password=mypassword
# 201  User registered successfully.

curl -i -X POST localhost:8080/login -d email=test@example.com -d password=mypassword
# 200  Login successful
```

| Case | Status | Detail |
| --- | --- | --- |
| Registration succeeds | 201 | `User registered successfully.` |
| Email already registered (case-insensitive) | 409 | `Email is already registered.` |
| Invalid or missing fields | 400 | `errors` lists the messages per field |
| Login succeeds | 200 | `Login successful` |
| Wrong password or unknown email | 401 | `Invalid email or password.` |
| Too many failed logins | 429 | `Retry-After` header gives the seconds to wait |

Example of a validation error:

```json
{
  "title": "Invalid request",
  "status": 400,
  "detail": "One or more fields are invalid.",
  "instance": "/register",
  "errors": {
    "email": ["Email format is invalid."],
    "password": ["Password must be between 8 and 64 characters."]
  }
}
```

## Security decisions

- **Password hashing**: BCrypt with cost 12 (`auth.password.bcrypt-strength`). The database stores only the hash.
- **Password rules**: 8 to 64 characters, no composition rules, following NIST SP 800-63B.
  A password may not exceed 72 UTF-8 bytes, because BCrypt ignores everything after byte 72.
- **No user enumeration on login**: an unknown email and a wrong password give the same 401 response.
  For an unknown email the service still runs a BCrypt check against a dummy hash, so the response time matches too.
  Registration must report a duplicate email (the spec requires it), so registration does reveal which emails exist.
- **Brute-force protection**: 5 failed logins lock the account for 15 minutes (`auth.login-protection.*`).
  The failure counter is updated in a single atomic SQL `UPDATE`, so parallel requests cannot bypass the limit.
- **Email normalization**: emails are trimmed and lower-cased before they are stored or looked up.
- **No secrets in responses or logs**: validation errors never echo the submitted values,
  and the request records mask the password in `toString()`.
- **Spring Security**: stateless, with no session and no cookie, so CSRF protection is off.
  Default security headers are on. Every endpoint other than `/register` and `/login` is denied.
- **Transactions**: BCrypt runs outside any database transaction, so a slow hash never holds a pooled connection.

## Database access

Each request runs at most two indexed queries on a single table, with no entity relationships, so N+1 queries cannot occur.

| Request | Queries |
| --- | --- |
| Register | `exists by email`, then `insert` |
| Login | `select by email`, then an `update` only after a failed attempt or the first success after failures |

## Structure

```text
com.example.loginapi
├── auth/                  AuthController, AuthService
│   ├── dto/               RegisterRequest, LoginRequest, validation rules
│   └── exception/         domain exceptions, mapped to HTTP in GlobalExceptionHandler
├── user/                  User entity, UserRepository
├── config/                SecurityConfig, AuthProperties
└── common/
    ├── validation/        @MaxUtf8Bytes constraint
    └── web/               GlobalExceptionHandler
```

## Testing

### With Postman

1. Start the app: `./mvnw spring-boot:run`.
2. In Postman, choose **Import** and select `postman/login-api.postman_collection.json`.
3. To run every check, open the collection, choose **Run collection**, and keep the default order.
   Each request has assertions on the status and the body, and the results show which ones passed.
4. To try one request by hand, open it and choose **Send**. Run **Register - success** first: it creates the account that the login requests use.

Each run creates new email addresses, so the collection can run again without restarting the app.
The base URL is the collection variable `baseUrl`, `http://localhost:8080` by default.

### Automated tests

`AuthControllerIntegrationTest` starts the full application against H2 and calls the endpoints through MockMvc.
It mocks the `Clock` so that the lockout expiry can be tested without waiting.

Covered:

- Registration: success with a BCrypt hash stored, duplicate email (any letter case, surrounding spaces),
  invalid email, short password, missing fields, password over 72 bytes, no password echoed in errors, JSON body.
- Login: success, any letter case in the email, JSON body, the same response for a wrong password and an unknown email,
  blank fields, lockout after too many failures with `Retry-After`, unlock after the lock duration, counter reset after a success.
- Security: other paths return 403, `GET` on an auth endpoint returns 405.

Not covered yet:

- Concurrent requests: two registrations of the same email at once, and parallel failed logins against the lockout limit.
- Response time of an unknown email compared with a wrong password.
- The generic 500 response, and the 72-byte limit on the login endpoint.

## Out of scope

- Session or token issuing (such as a JWT) after login: the spec asks only for the login result.
- Rate limiting by IP address and checking passwords against breach lists (for example Have I Been Pwned).
  In production these belong at the API gateway and in registration.
- Persistent storage: switching to PostgreSQL only needs a different datasource URL and driver.
