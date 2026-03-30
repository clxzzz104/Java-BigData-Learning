package com.charging.analysis.controller;

import com.alibaba.fastjson.JSON;
import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.model.AuthSession;
import com.charging.analysis.model.ChargingEvent;
import com.charging.analysis.service.AuditLogService;
import com.charging.analysis.service.AuthService;
import com.charging.analysis.service.DataAnalysisService;
import com.charging.analysis.service.DataSimulationService;
import com.charging.analysis.service.KafkaProducerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/data")
public class DataController {

    private final DataSimulationService dataSimulationService;
    private final DataAnalysisService dataAnalysisService;
    private final KafkaProducerService kafkaProducerService;
    private final AuthService authService;
    private final AuditLogService auditLogService;
    private final ClusterConfig clusterConfig;

    public DataController(DataSimulationService dataSimulationService,
                          DataAnalysisService dataAnalysisService,
                          KafkaProducerService kafkaProducerService,
                          AuthService authService,
                          AuditLogService auditLogService,
                          ClusterConfig clusterConfig) {
        this.dataSimulationService = dataSimulationService;
        this.dataAnalysisService = dataAnalysisService;
        this.kafkaProducerService = kafkaProducerService;
        this.authService = authService;
        this.auditLogService = auditLogService;
        this.clusterConfig = clusterConfig;
    }

    @PostMapping("/event")
    public ApiResponse<String> sendEvent(@RequestBody ChargingEvent event) {
        try {
            event.calculateDerivedFields();
            kafkaProducerService.sendChargingEvent(event);
            if (!clusterConfig.isBigDataMode()) {
                dataAnalysisService.addEvent(event);
                return ApiResponse.success("Event sent successfully", event.getEventId());
            }
            return ApiResponse.success(
                "Event queued to Kafka",
                event.getEventId(),
                asyncMeta("1 event queued")
            );
        } catch (Exception e) {
            log.error("Error sending event: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to send event: " + e.getMessage());
        }
    }

    @PostMapping("/events")
    public ApiResponse<String> sendEvents(@RequestBody List<ChargingEvent> events) {
        try {
            for (ChargingEvent event : events) {
                event.calculateDerivedFields();
                kafkaProducerService.sendChargingEvent(event);
            }
            if (!clusterConfig.isBigDataMode()) {
                dataAnalysisService.addEvents(events);
                return ApiResponse.success("Events sent successfully", events.size() + " events");
            }
            return ApiResponse.success(
                "Events queued to Kafka",
                events.size() + " events queued",
                asyncMeta(events.size() + " events queued")
            );
        } catch (Exception e) {
            log.error("Error sending events: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to send events: " + e.getMessage());
        }
    }

    @PostMapping("/simulate")
    public ApiResponse<String> simulateData(@RequestParam(defaultValue = "100") int count,
                                            @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            List<ChargingEvent> generatedEvents = dataSimulationService.generateBatchData(count);
            if (!clusterConfig.isBigDataMode()) {
                dataAnalysisService.addEvents(generatedEvents);
                recordAudit(authorization, "SIMULATE", "/api/data/simulate", "SUCCESS", count + " events generated locally");
                return ApiResponse.success("Simulation started", count + " events will be generated");
            }

            recordAudit(authorization, "SIMULATE", "/api/data/simulate", "SUCCESS", count + " events queued to Kafka");
            return ApiResponse.success(
                "Simulation queued to Kafka",
                count + " events queued",
                asyncMeta(count + " events queued")
            );
        } catch (Exception e) {
            recordAudit(authorization, "SIMULATE", "/api/data/simulate", "FAILED", e.getMessage());
            log.error("Error simulating data: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to simulate data: " + e.getMessage());
        }
    }

    @PostMapping("/upload")
    public ApiResponse<String> uploadFile(@RequestParam("file") MultipartFile file,
                                          @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            List<ChargingEvent> events = parseEvents(file);
            for (ChargingEvent event : events) {
                kafkaProducerService.sendChargingEvent(event);
            }

            if (!clusterConfig.isBigDataMode()) {
                dataAnalysisService.addEvents(events);
                recordAudit(authorization, "IMPORT", "/api/data/upload", "SUCCESS", events.size() + " events imported locally");
                return ApiResponse.success("File uploaded successfully", events.size() + " events imported");
            }

            recordAudit(authorization, "IMPORT", "/api/data/upload", "SUCCESS", events.size() + " events queued to Kafka");
            return ApiResponse.success(
                "File queued to Kafka",
                events.size() + " events queued",
                asyncMeta(events.size() + " events queued")
            );
        } catch (Exception e) {
            recordAudit(authorization, "IMPORT", "/api/data/upload", "FAILED", e.getMessage());
            log.error("Error uploading file: {}", e.getMessage(), e);
            return ApiResponse.error("Failed to upload file: " + e.getMessage());
        }
    }

    @GetMapping("/status")
    public ApiResponse<String> getStatus() {
        return ApiResponse.success("Data service is running");
    }

    private List<ChargingEvent> parseEvents(MultipartFile file) throws Exception {
        List<ChargingEvent> events = new ArrayList<>();
        String filename = file.getOriginalFilename();

        if (filename != null && filename.endsWith(".csv")) {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                boolean isHeader = true;
                while ((line = reader.readLine()) != null) {
                    if (isHeader) {
                        isHeader = false;
                        continue;
                    }
                    String[] fields = line.split(",");
                    if (fields.length >= 22) {
                        ChargingEvent event = ChargingEvent.builder()
                            .eventId(fields[0])
                            .stationId(fields[1])
                            .vehicleId(fields[2])
                            .chargingEnergy(Double.parseDouble(fields[5]))
                            .chargingDuration(Integer.parseInt(fields[6]))
                            .avgPower(Double.parseDouble(fields[7]))
                            .maxPower(Double.parseDouble(fields[8]))
                            .minPower(Double.parseDouble(fields[9]))
                            .startSoc(Integer.parseInt(fields[10]))
                            .endSoc(Integer.parseInt(fields[11]))
                            .electricityPrice(Double.parseDouble(fields[12]))
                            .province(fields[13])
                            .city(fields[14])
                            .district(fields[15])
                            .vehicleType(fields[16])
                            .vehicleBrand(fields[17])
                            .userType(fields[18])
                            .temperature(Double.parseDouble(fields[19]))
                            .latitude(Double.parseDouble(fields[20]))
                            .longitude(Double.parseDouble(fields[21]))
                            .build();
                        event.calculateDerivedFields();
                        events.add(event);
                    }
                }
            }
        } else if (filename != null && filename.endsWith(".json")) {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            if (content.trim().startsWith("[")) {
                events = JSON.parseArray(content, ChargingEvent.class);
            } else {
                ChargingEvent event = JSON.parseObject(content, ChargingEvent.class);
                events.add(event);
            }
            for (ChargingEvent event : events) {
                event.calculateDerivedFields();
            }
        }

        return events;
    }

    private void recordAudit(String authorization, String action, String resource, String status, String details) {
        String username = "anonymous";
        String role = "guest";

        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7).trim();
            if (!token.isEmpty()) {
                AuthSession session = authService.findSession(token);
                if (session != null) {
                    username = session.getUsername();
                    role = session.getRole();
                }
            }
        }

        auditLogService.record(username, role, action, resource, status, details);
    }

    private Map<String, Object> asyncMeta(String detail) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("source", "bigdata");
        meta.put("processingMode", "async");
        meta.put("refreshHint", "Refresh the dashboard after Flink/Hudi/Hive updates complete");
        meta.put("detail", detail);
        return meta;
    }
}
