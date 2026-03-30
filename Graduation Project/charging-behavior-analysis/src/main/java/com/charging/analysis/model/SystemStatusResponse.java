package com.charging.analysis.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemStatusResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private String status;
    private String service;
    private Long timestamp;
    private Long uptimeMs;
    private Integer activeSessions;
    private Integer auditLogEntries;
    private String runtimeMode;
    private String jobControl;
    private Map<String, String> components;
}
