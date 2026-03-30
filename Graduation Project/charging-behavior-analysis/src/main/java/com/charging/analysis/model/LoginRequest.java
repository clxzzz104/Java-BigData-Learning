package com.charging.analysis.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@ToString(exclude = {"password"})
@EqualsAndHashCode(exclude = {"password"})
public class LoginRequest {
    private String username;
    private String password;
}
