package com.tradewise.userservice.controller;

import com.tradewise.userservice.dto.AuthResponse;
import com.tradewise.userservice.dto.LoginRequest;
import com.tradewise.userservice.dto.RegisterRequest;
import com.tradewise.userservice.dto.RefreshTokenRequest;
import com.tradewise.userservice.dto.UserResponse;
import com.tradewise.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/users")
@Slf4j
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
           @Valid @RequestBody RegisterRequest registerRequest){

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.register(registerRequest));
    }


    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request){

        return ResponseEntity.status(HttpStatus.OK)
                .body(userService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(userService.refresh(request));
    }


    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMyProfile(@RequestHeader("X-User-Id") String userId){

        return ResponseEntity.ok(userService.getUserById(userId));
    }



    @GetMapping("/internal/{userId}")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable String userId){

        return ResponseEntity.ok(userService.getUserById(userId));
    }



    @PostMapping("/{userId}/funds/add")
    public ResponseEntity<UserResponse> addFunds(
            @PathVariable String userId,
            @RequestParam BigDecimal amount){

        return ResponseEntity.ok(userService.addFunds(userId,amount));
    }


    @PostMapping("/internal/{userId}/funds/deduct")
    public ResponseEntity<UserResponse> deductFunds(
            @PathVariable String userId,
            @RequestParam BigDecimal amount){

        return ResponseEntity.ok(userService.deductFunds(userId,amount));
    }


    @PostMapping("/internal/{userId}/funds/credit")
    public ResponseEntity<UserResponse> creditFunds(
            @PathVariable String userId,
            @RequestParam BigDecimal amount){

        return ResponseEntity.ok(userService.addFunds(userId,amount));
    }



}
