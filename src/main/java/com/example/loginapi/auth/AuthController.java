package com.example.loginapi.auth;

import com.example.loginapi.auth.dto.LoginRequest;
import com.example.loginapi.auth.dto.RegisterRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Each endpoint accepts application/x-www-form-urlencoded (the required format) and application/json.
 * Both variants share one validation and one code path.
 */
@RestController
public class AuthController {

    static final String REGISTER_SUCCESS = "User registered successfully.";
    static final String LOGIN_SUCCESS = "Login successful";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> register(@Valid @ModelAttribute RegisterRequest request) {
        authService.register(request.email(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(REGISTER_SUCCESS);
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> registerJson(@Valid @RequestBody RegisterRequest request) {
        return register(request);
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> login(@Valid @ModelAttribute LoginRequest request) {
        authService.login(request.email(), request.password());
        return ResponseEntity.ok(LOGIN_SUCCESS);
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> loginJson(@Valid @RequestBody LoginRequest request) {
        return login(request);
    }
}
