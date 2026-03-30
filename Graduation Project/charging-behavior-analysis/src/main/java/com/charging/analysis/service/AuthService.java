package com.charging.analysis.service;

import com.charging.analysis.model.AuthSession;
import com.charging.analysis.model.LoginResponse;
import com.charging.analysis.model.User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private final DemoUserStoreService demoUserStoreService;
    private final AuditLogService auditLogService;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(DemoUserStoreService demoUserStoreService, AuditLogService auditLogService) {
        this.demoUserStoreService = demoUserStoreService;
        this.auditLogService = auditLogService;
    }

    public LoginResponse login(String username, String password) {
        cleanupExpiredSessions();

        User user = demoUserStoreService.findByUsername(username);
        if (user == null || !user.getPassword().equals(password)) {
            auditLogService.record(username, "unknown", "LOGIN", "/api/auth/login", "FAILED", "Invalid username or password");
            throw new IllegalArgumentException("Invalid username or password");
        }

        String token = UUID.randomUUID().toString();
        sessions.put(token, AuthSession.builder()
            .token(token)
            .username(user.getUsername())
            .role(user.getRole())
            .expireAt(LocalDateTime.now().plusHours(8))
            .build());

        auditLogService.record(user.getUsername(), user.getRole(), "LOGIN", "/api/auth/login", "SUCCESS", "User login success");

        return LoginResponse.builder()
            .token(token)
            .username(user.getUsername())
            .role(user.getRole())
            .displayName(user.getDisplayName())
            .build();
    }

    public AuthSession findSession(String token) {
        cleanupExpiredSessions();

        AuthSession session = sessions.get(token);
        if (session == null) {
            return null;
        }
        return session;
    }

    public void logout(String token) {
        cleanupExpiredSessions();
        AuthSession removed = sessions.remove(token);
        if (removed != null) {
            auditLogService.record(removed.getUsername(), removed.getRole(), "LOGOUT", "/api/auth/logout", "SUCCESS", "User logout success");
        }
    }

    public int activeSessionCount() {
        cleanupExpiredSessions();
        return sessions.size();
    }

    private void cleanupExpiredSessions() {
        LocalDateTime now = LocalDateTime.now();
        sessions.entrySet().removeIf(entry -> {
            LocalDateTime expireAt = entry.getValue().getExpireAt();
            return expireAt != null && now.isAfter(expireAt);
        });
    }
}
