package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthService.AuthResponse signup(@Valid @RequestBody SignupRequest request) {
        return auth.signup(request.email(), request.password(), request.name());
    }

    @PostMapping("/login")
    public AuthService.AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password());
    }

    public record SignupRequest(@NotBlank @Email @Size(max = 255) String email,
                                @NotBlank @Size(min = 8, max = 72) String password,
                                @NotBlank @Size(min = 2, max = 100) String name) {}
    public record LoginRequest(@NotBlank @Email @Size(max = 255) String email,
                               @NotBlank @Size(min = 1, max = 72) String password) {}
}
