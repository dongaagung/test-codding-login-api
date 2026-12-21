package com.example.loginapi.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.loginapi.user.User;
import com.example.loginapi.user.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {
        "auth.password.bcrypt-strength=4",
        "auth.login-protection.max-failed-attempts=3",
        "auth.login-protection.lock-duration=15m"
})
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    private static final String EMAIL = "test@example.com";
    private static final String PASSWORD = "mypassword";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setUp() {
        userRepository.deleteAllInBatch();
        when(clock.instant()).thenReturn(NOW);
    }

    @Nested
    class Register {

        @Test
        void registersUserAndStoresOnlyBcryptHash() throws Exception {
            register(EMAIL, PASSWORD)
                    .andExpect(status().isCreated())
                    .andExpect(content().string("User registered successfully."));

            User saved = userRepository.findByEmail(EMAIL).orElseThrow();
            assertThat(saved.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2a$");
            assertThat(passwordEncoder.matches(PASSWORD, saved.getPasswordHash())).isTrue();
        }

        @Test
        void acceptsJsonBody() throws Exception {
            mockMvc.perform(post("/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(content().string("User registered successfully."));
        }

        @Test
        void rejectsDuplicateEmailIgnoringCaseAndSpaces() throws Exception {
            register(EMAIL, PASSWORD).andExpect(status().isCreated());

            register("  TEST@Example.com ", "another-password")
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.detail").value("Email is already registered."));
        }

        @Test
        void rejectsInvalidEmailAndShortPassword() throws Exception {
            register("not-an-email", "short")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email", contains("Email format is invalid.")))
                    .andExpect(jsonPath("$.errors.password", contains("Password must be between 8 and 64 characters.")));
        }

        @Test
        void rejectsMissingFields() throws Exception {
            mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_FORM_URLENCODED))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email", hasItem("Email is required.")))
                    .andExpect(jsonPath("$.errors.password", hasItem("Password is required.")));
        }

        @Test
        void rejectsPasswordLongerThanBcryptLimit() throws Exception {
            // 30 characters but 90 UTF-8 bytes: within the character limit, over BCrypt's 72-byte limit.
            register(EMAIL, "€".repeat(30))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.password", contains("Password is too long.")));
        }

        @Test
        void doesNotEchoSubmittedPassword() throws Exception {
            String rejected = register("not-an-email", "short-pw")
                    .andExpect(status().isBadRequest())
                    .andReturn().getResponse().getContentAsString();

            assertThat(rejected).doesNotContain("short-pw");
        }
    }

    @Nested
    class Login {

        @BeforeEach
        void registerUser() throws Exception {
            register(EMAIL, PASSWORD).andExpect(status().isCreated());
        }

        @Test
        void succeedsWithCorrectCredentials() throws Exception {
            login(EMAIL, PASSWORD)
                    .andExpect(status().isOk())
                    .andExpect(content().string("Login successful"));
        }

        @Test
        void emailIsCaseInsensitive() throws Exception {
            login("Test@Example.COM", PASSWORD).andExpect(status().isOk());
        }

        @Test
        void acceptsJsonBody() throws Exception {
            mockMvc.perform(post("/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(content().string("Login successful"));
        }

        @Test
        void wrongPasswordAndUnknownEmailGiveTheSameResponse() throws Exception {
            String wrongPassword = login(EMAIL, "wrong-password")
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();

            String unknownEmail = login("nobody@example.com", PASSWORD)
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();

            assertThat(unknownEmail).isEqualTo(wrongPassword).contains("Invalid email or password.");
        }

        @Test
        void rejectsBlankFields() throws Exception {
            login("", "")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email", hasItem("Email is required.")))
                    .andExpect(jsonPath("$.errors.password", hasItem("Password is required.")));
        }

        @Test
        void locksAccountAfterTooManyFailures() throws Exception {
            failLogin(3);

            login(EMAIL, PASSWORD)
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", String.valueOf(Duration.ofMinutes(15).toSeconds())))
                    .andExpect(jsonPath("$.detail").value("Too many failed login attempts. Try again later."));
        }

        @Test
        void unlocksAfterLockDurationPasses() throws Exception {
            failLogin(3);

            when(clock.instant()).thenReturn(NOW.plus(Duration.ofMinutes(15)));

            login(EMAIL, PASSWORD).andExpect(status().isOk());
            User user = userRepository.findByEmail(EMAIL).orElseThrow();
            assertThat(user.getFailedLoginAttempts()).isZero();
            assertThat(user.getLockedUntil()).isNull();
        }

        @Test
        void successfulLoginResetsFailureCounter() throws Exception {
            failLogin(2);
            login(EMAIL, PASSWORD).andExpect(status().isOk());

            failLogin(2);
            login(EMAIL, PASSWORD).andExpect(status().isOk());
        }

        private void failLogin(int times) throws Exception {
            for (int i = 0; i < times; i++) {
                login(EMAIL, "wrong-password").andExpect(status().isUnauthorized());
            }
        }
    }

    @Test
    void otherEndpointsAreDenied() throws Exception {
        mockMvc.perform(post("/admin")).andExpect(status().isForbidden());
    }

    @Test
    void getOnAuthEndpointIsMethodNotAllowed() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isMethodNotAllowed());
    }

    private ResultActions register(String email, String password) throws Exception {
        return mockMvc.perform(post("/register")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("email", email)
                .param("password", password));
    }
}
