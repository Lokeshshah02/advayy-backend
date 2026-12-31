package com.advayy.backend.controller;

import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.model.Notification;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuthService authService;

    @GetMapping
    public ResponseEntity<?> getUserNotifications() {
        try {
            User currentUser = authService.getCurrentUser();
            List<Notification> notifications = notificationService.getUserNotifications(currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Notifications loaded successfully!", notifications));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/unread-count")
    public ResponseEntity<?> getUnreadCount() {
        try {
            User currentUser = authService.getCurrentUser();
            long unreadCount = notificationService.getUnreadCount(currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Unread notification count loaded!", Map.of("unreadCount", unreadCount)));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<?> markAsRead(@PathVariable String id) {
        try {
            Notification notification = notificationService.markAsRead(id);
            return ResponseEntity.ok(new ApiResponse(true, "Notification marked as read!", notification));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/read-all")
    public ResponseEntity<?> markAllAsRead() {
        try {
            User currentUser = authService.getCurrentUser();
            notificationService.markAllAsRead(currentUser.getId());
            return ResponseEntity.ok(new ApiResponse(true, "All notifications marked as read!"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
