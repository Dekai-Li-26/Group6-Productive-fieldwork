package com.lidekai.smartpool.controller;

import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.Result;
import com.lidekai.smartpool.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record LoginRequest(String username, String password) {
    }

    @PostMapping("/login")
    public Result<LoginUser> login(@RequestBody LoginRequest body, HttpServletRequest request) {
        return Result.ok(authService.login(body.username(), body.password(), request));
    }

    @GetMapping("/me")
    public Result<LoginUser> me(HttpSession session) {
        return Result.ok(authService.current(session));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        authService.logout(session);
        return Result.ok();
    }
}
