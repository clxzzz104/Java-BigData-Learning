package com.charging.analysis.model;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@Builder
@ToString(exclude = {"token"})
@EqualsAndHashCode(exclude = {"token"})
public class LoginResponse {
    private String token;
    private String username;
    private String role;
    private String displayName;
}
