package com.charging.analysis.controller;

import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.model.PasswordChangeRequest;
import com.charging.analysis.model.ProfileUpdateRequest;
import com.charging.analysis.model.User;
import com.charging.analysis.security.AuthContext;
import com.charging.analysis.security.RequireRole;
import com.charging.analysis.service.AuditLogService;
import com.charging.analysis.service.DemoUserStoreService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/profile")
@RequireRole({"admin", "grid_operator", "pile_operator"})
public class ProfileController {

    private final DemoUserStoreService demoUserStoreService;
    private final AuditLogService auditLogService;

    public ProfileController(DemoUserStoreService demoUserStoreService, AuditLogService auditLogService) {
        this.demoUserStoreService = demoUserStoreService;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> currentUser() {
        User current = AuthContext.get();
        return ApiResponse.success(toProfilePayload(current));
    }

    @PutMapping("/me")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateProfile(@RequestBody ProfileUpdateRequest request) {
        User current = AuthContext.get();
        User updated = demoUserStoreService.updateProfile(current.getUsername(), request);
        if (updated == null) {
            auditLogService.record(current.getUsername(), current.getRole(), "PROFILE_UPDATE", "/api/profile/me", "FAILED", "User not found");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "User not found"));
        }

        auditLogService.record(current.getUsername(), current.getRole(), "PROFILE_UPDATE", "/api/profile/me", "SUCCESS", "Profile updated");
        return ResponseEntity.ok(ApiResponse.success(toProfilePayload(updated)));
    }

    @PostMapping("/password")
    public ResponseEntity<ApiResponse<String>> changePassword(@RequestBody PasswordChangeRequest request) {
        User current = AuthContext.get();
        if (request == null || isBlank(request.getOldPassword()) || isBlank(request.getNewPassword())) {
            auditLogService.record(current.getUsername(), current.getRole(), "PASSWORD_CHANGE", "/api/profile/password", "FAILED", "Missing password fields");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "oldPassword and newPassword are required"));
        }

        boolean changed = demoUserStoreService.changePassword(current.getUsername(), request.getOldPassword(), request.getNewPassword());
        if (!changed) {
            auditLogService.record(current.getUsername(), current.getRole(), "PASSWORD_CHANGE", "/api/profile/password", "FAILED", "Old password mismatch");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(400, "Old password is incorrect"));
        }

        auditLogService.record(current.getUsername(), current.getRole(), "PASSWORD_CHANGE", "/api/profile/password", "SUCCESS", "Password updated");
        return ResponseEntity.ok(ApiResponse.success("password changed"));
    }

    private Map<String, Object> toProfilePayload(User user) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", user.getId());
        payload.put("username", user.getUsername());
        payload.put("displayName", user.getDisplayName());
        payload.put("email", user.getEmail());
        payload.put("phone", user.getPhone());
        payload.put("role", user.getRole());
        payload.put("province", user.getProvince());
        payload.put("city", user.getCity());
        payload.put("status", user.getStatus());
        return payload;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
