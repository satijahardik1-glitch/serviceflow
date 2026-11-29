package com.serviceflow.web;

import com.serviceflow.security.UserPrincipal;
import com.serviceflow.service.AuthService;
import com.serviceflow.web.dto.Dto.LoginRequest;
import com.serviceflow.web.dto.Dto.RegisterRequest;
import com.serviceflow.web.dto.Dto.TokenOut;
import com.serviceflow.web.dto.Dto.UserOut;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenOut register(@Valid @RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/login")
    public TokenOut login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request);
    }

    @GetMapping("/me")
    public UserOut me(@AuthenticationPrincipal UserPrincipal principal) {
        return auth.me(principal.id());
    }
}
