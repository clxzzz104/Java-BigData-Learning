package com.charging.analysis.controller;

import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.model.SystemStatusResponse;
import com.charging.analysis.service.AuditLogService;
import com.charging.analysis.service.AuthService;
import com.charging.analysis.service.cluster.ClusterStatusService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api")
public class SystemController {

    private static final long START_TIME = System.currentTimeMillis();

    private final ClusterConfig clusterConfig;
    private final AuthService authService;
    private final AuditLogService auditLogService;
    private final ClusterStatusService clusterStatusService;

    public SystemController(ClusterConfig clusterConfig,
                            AuthService authService,
                            AuditLogService auditLogService,
                            ClusterStatusService clusterStatusService) {
        this.clusterConfig = clusterConfig;
        this.authService = authService;
        this.auditLogService = auditLogService;
        this.clusterStatusService = clusterStatusService;
    }

    @GetMapping({"/health", "/system/health"})
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("service", "charging-behavior-analysis");
        health.put("timestamp", System.currentTimeMillis());
        return ApiResponse.success(health);
    }

    @GetMapping({"/info", "/system/info"})
    public ApiResponse<Map<String, Object>> info() {
        Map<String, Object> info = new HashMap<>();
        info.put("name", "Charging Behavior Analysis");
        info.put("version", "1.0.0");
        info.put("description", "Charging behavior analytics service");
        info.put("author", "Graduation Project");
        return ApiResponse.success(info);
    }

    @GetMapping("/system/status")
    public ApiResponse<SystemStatusResponse> status() {
        SystemStatusResponse response = SystemStatusResponse.builder()
            .status("UP")
            .service("charging-behavior-analysis")
            .timestamp(System.currentTimeMillis())
            .uptimeMs(System.currentTimeMillis() - START_TIME)
            .activeSessions(authService.activeSessionCount())
            .auditLogEntries(auditLogService.count())
            .runtimeMode(clusterConfig.isBigDataMode() ? "bigdata" : "simulation")
            .jobControl(clusterConfig.getJobControl())
            .components(clusterStatusService.getComponentStateSummary())
            .build();
        return ApiResponse.success(response);
    }
}
