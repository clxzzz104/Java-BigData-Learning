package com.charging.analysis.service;

import com.charging.analysis.model.User;
import com.charging.analysis.model.ProfileUpdateRequest;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class DemoUserStoreService {

    private final Map<String, User> users = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        users.put("admin", User.builder()
            .id(1L)
            .username("admin")
            .password("admin123")
            .displayName("系统管理员")
            .role("admin")
            .status(1)
            .build());
        users.put("grid", User.builder()
            .id(2L)
            .username("grid")
            .password("grid123")
            .displayName("电网人员")
            .role("grid_operator")
            .status(1)
            .build());
        users.put("pile", User.builder()
            .id(3L)
            .username("pile")
            .password("pile123")
            .displayName("桩企运维")
            .role("pile_operator")
            .status(1)
            .build());
    }

    public User findByUsername(String username) {
        return users.get(username);
    }

    public void save(User user) {
        users.put(user.getUsername(), user);
    }

    public User updateProfile(String username, ProfileUpdateRequest request) {
        User existing = users.get(username);
        if (existing == null) {
            return null;
        }

        User updated = User.builder()
            .id(existing.getId())
            .username(existing.getUsername())
            .password(existing.getPassword())
            .displayName(request.getDisplayName() != null ? request.getDisplayName() : existing.getDisplayName())
            .email(request.getEmail() != null ? request.getEmail() : existing.getEmail())
            .phone(request.getPhone() != null ? request.getPhone() : existing.getPhone())
            .role(existing.getRole())
            .province(request.getProvince() != null ? request.getProvince() : existing.getProvince())
            .city(request.getCity() != null ? request.getCity() : existing.getCity())
            .status(existing.getStatus())
            .createTime(existing.getCreateTime())
            .updateTime(LocalDateTime.now())
            .build();

        users.put(username, updated);
        return updated;
    }

    public boolean changePassword(String username, String oldPassword, String newPassword) {
        User existing = users.get(username);
        if (existing == null || oldPassword == null || !oldPassword.equals(existing.getPassword())) {
            return false;
        }

        User updated = User.builder()
            .id(existing.getId())
            .username(existing.getUsername())
            .password(newPassword)
            .displayName(existing.getDisplayName())
            .email(existing.getEmail())
            .phone(existing.getPhone())
            .role(existing.getRole())
            .province(existing.getProvince())
            .city(existing.getCity())
            .status(existing.getStatus())
            .createTime(existing.getCreateTime())
            .updateTime(LocalDateTime.now())
            .build();

        users.put(username, updated);
        return true;
    }
}
