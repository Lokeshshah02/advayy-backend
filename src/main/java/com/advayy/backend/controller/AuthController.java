package com.advayy.backend.controller;

import com.advayy.backend.dto.request.ChangePasswordRequest;
import com.advayy.backend.dto.request.CreateAdminRequest;
import com.advayy.backend.dto.request.ForgotPasswordRequest;
import com.advayy.backend.dto.request.LoginRequest;
import com.advayy.backend.dto.request.ResetPasswordRequest;
import com.advayy.backend.dto.request.SignUpRequest;
import com.advayy.backend.dto.request.UpdateProfileRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.JwtResponse;
import com.advayy.backend.dto.response.UserProfileResponse;
import com.advayy.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @PostMapping("/signup")
    public ResponseEntity<?> registerUser(@Valid @RequestBody SignUpRequest signUpRequest) {
        try {
            JwtResponse jwtResponse = authService.registerUser(signUpRequest);
            return ResponseEntity.ok(new ApiResponse(true, "User registered successfully!", jwtResponse));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/create-admin")
    public ResponseEntity<?> createAdmin(
            @Valid @RequestBody CreateAdminRequest request,
            @RequestHeader(value = "X-Admin-Setup-Key", required = false) String setupKey) {
        try {
            JwtResponse jwtResponse = authService.createAdminUser(request, setupKey);
            return ResponseEntity.ok(new ApiResponse(true, "Admin created successfully!", jwtResponse));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        try {
            JwtResponse jwtResponse = authService.authenticateUser(loginRequest);
            return ResponseEntity.ok(new ApiResponse(true, "Login successful!", jwtResponse));
        } catch (Exception ex) {
            return ResponseEntity.status(401).body(new ApiResponse(false, "Invalid email or password!"));
        }
    }

    @GetMapping("/profile")
    public ResponseEntity<?> getUserProfile() {
        try {
            UserProfileResponse profile = authService.getCurrentUserProfile();
            return ResponseEntity.ok(new ApiResponse(true, "Profile loaded successfully!", profile));
        } catch (Exception ex) {
            return ResponseEntity.status(401).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/profile")
    public ResponseEntity<?> updateUserProfile(@Valid @RequestBody UpdateProfileRequest request) {
        try {
            UserProfileResponse profile = authService.updateCurrentUserProfile(request);
            return ResponseEntity.ok(new ApiResponse(true, "Profile updated successfully!", profile));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(401).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        try {
            authService.changePassword(request);
            return ResponseEntity.ok(new ApiResponse(true, "Password updated successfully!"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(401).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.requestPasswordReset(request.getEmail());
        return ResponseEntity.ok(new ApiResponse(
                true,
                "If an account exists for that email, a 6-digit reset code has been generated."
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        try {
            authService.resetPassword(request);
            return ResponseEntity.ok(new ApiResponse(true, "Password reset successfully!"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/account")
    public ResponseEntity<?> deleteAccount() {
        try {
            authService.deleteCurrentAccount();
            return ResponseEntity.ok(new ApiResponse(true, "Account deleted successfully!"));
        } catch (Exception ex) {
            return ResponseEntity.status(401).body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse> handleValidationError(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse("Invalid request.");
        return ResponseEntity.badRequest().body(new ApiResponse(false, message));
    }
}
