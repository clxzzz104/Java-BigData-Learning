package com.charging.analysis.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLogEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long timestamp;
    private String username;
    private String role;
    private String action;
    private String resource;
    private String status;
    private String details;
}
