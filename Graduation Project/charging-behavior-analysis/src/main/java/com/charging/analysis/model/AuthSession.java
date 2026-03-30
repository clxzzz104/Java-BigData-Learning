package com.charging.analysis.model;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@Data
@Builder
@ToString(exclude = {"token"})
@EqualsAndHashCode(exclude = {"token"})
public class AuthSession {
    private String token;
    private String username;
    private String role;
    private LocalDateTime expireAt;
}
