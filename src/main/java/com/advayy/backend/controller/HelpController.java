package com.advayy.backend.controller;

import com.advayy.backend.dto.request.HelpComplaintRequest;
import com.advayy.backend.dto.request.HelpGuideRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.HelpCenterResponse;
import com.advayy.backend.model.HelpComplaint;
import com.advayy.backend.model.HelpGuide;
import com.advayy.backend.model.User;
import com.advayy.backend.model.UserRole;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.HelpService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/help")
public class HelpController {

    @Autowired
    private HelpService helpService;

    @Autowired
    private AuthService authService;

    @GetMapping
    public ResponseEntity<?> getHelpByRole(@RequestParam(required = false) UserRole role) {
        User currentUser = authService.getCurrentUser();
        HelpCenterResponse response = helpService.getHelpForRole(currentUser.getRole(), role);
        return ResponseEntity.ok(new ApiResponse(true, "Help instructions loaded successfully!", response));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllHelpGuides() {
        List<HelpGuide> guides = helpService.getAllHelpGuides();
        return ResponseEntity.ok(new ApiResponse(true, "All help guides loaded successfully!", guides));
    }

    @PostMapping("/shortcuts")
    @PreAuthorize("hasAnyRole('ADMIN', 'STORE_MANAGER')")
    public ResponseEntity<?> addHelpShortcutInstruction(@Valid @RequestBody HelpGuideRequest request) {
        try {
            User currentUser = authService.getCurrentUser();
            HelpGuide created = helpService.addHelpShortcutOrInstruction(request, currentUser);
            return ResponseEntity.ok(new ApiResponse(true, "Help shortcut instruction added successfully!", created));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/shortcuts/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateHelpShortcutInstruction(@PathVariable String id, @RequestBody HelpGuideRequest request) {
        try {
            User currentUser = authService.getCurrentUser();
            HelpGuide updated = helpService.updateHelpGuide(id, request, currentUser);
            return ResponseEntity.ok(new ApiResponse(true, "Help instruction updated successfully!", updated));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/shortcuts/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteHelpShortcutInstruction(@PathVariable String id) {
        try {
            User currentUser = authService.getCurrentUser();
            helpService.deleteHelpGuide(id, currentUser);
            return ResponseEntity.ok(new ApiResponse(true, "Help instruction deleted successfully!"));
        } catch (SecurityException ex) {
            return ResponseEntity.status(403).body(new ApiResponse(false, ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/complaints")
    public ResponseEntity<?> submitComplaint(@Valid @RequestBody HelpComplaintRequest request) {
        try {
            User currentUser = authService.getCurrentUser();
            HelpComplaint complaint = helpService.submitComplaint(request, currentUser);
            return ResponseEntity.ok(new ApiResponse(true, "Complaint submitted successfully!", complaint));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/complaints/my")
    public ResponseEntity<?> getMyComplaints() {
        User currentUser = authService.getCurrentUser();
        List<HelpComplaint> complaints = helpService.getMyComplaints(currentUser.getId());
        return ResponseEntity.ok(new ApiResponse(true, "My complaints loaded successfully!", complaints));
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
