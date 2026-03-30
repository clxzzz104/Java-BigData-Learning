package com.charging.analysis.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"password"})
@EqualsAndHashCode(exclude = {"password"})
public class User implements Serializable {
    
    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String password;
    private String displayName;
    private String email;
    private String phone;
    private String role;
    private String province;
    private String city;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
