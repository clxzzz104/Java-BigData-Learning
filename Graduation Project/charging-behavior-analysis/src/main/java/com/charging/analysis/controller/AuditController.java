package com.charging.analysis.controller;

import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.model.AuditLogEntry;
import com.charging.analysis.security.RequireRole;
import com.charging.analysis.service.AuditLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequireRole({"admin"})
public class AuditController {

    private final AuditLogService auditLogService;

    public AuditController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping("/logs")
    public ApiResponse<List<AuditLogEntry>> listAuditLogs() {
        return ApiResponse.success(auditLogService.listAll());
    }
}
