package com.charging.analysis.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.profiles.active=local")
@AutoConfigureMockMvc
class AuditControllerTest {

    @Resource
    private MockMvc mockMvc;

    @Resource
    private ObjectMapper objectMapper;

    @Test
    void adminCanViewAuditLogs() throws Exception {
        login("grid", "grid123");
        String adminToken = login("admin", "admin123");

        mockMvc.perform(get("/api/audit/logs")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data[0].action").exists())
            .andExpect(jsonPath("$.data[0].username").exists());
    }

    @Test
    void nonAdminCannotViewAuditLogs() throws Exception {
        String gridToken = login("grid", "grid123");

        mockMvc.perform(get("/api/audit/logs")
                .header("Authorization", "Bearer " + gridToken))
            .andExpect(status().isForbidden());
    }

    @Test
    void systemStatusExposesSimulationRuntimeAndComponentStates() throws Exception {
        mockMvc.perform(get("/api/system/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.runtimeMode").value("simulation"))
            .andExpect(jsonPath("$.data.components.kafka").exists())
            .andExpect(jsonPath("$.data.components.flink").exists())
            .andExpect(jsonPath("$.data.components.hudi").exists())
            .andExpect(jsonPath("$.data.components.hive").exists());
    }

    @Test
    void adminAuditLogsCaptureSimulationAndUploadActions() throws Exception {
        String adminToken = login("admin", "admin123");

        mockMvc.perform(post("/api/data/simulate")
                .header("Authorization", "Bearer " + adminToken)
                .param("count", "1"))
            .andExpect(status().isOk());

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "event.json",
            MediaType.APPLICATION_JSON_VALUE,
            ("{" +
                "\"eventId\":\"manual-1\"," +
                "\"stationId\":\"station-1\"," +
                "\"vehicleId\":\"vehicle-1\"," +
                "\"startTime\":\"2026-03-26 08:00:00\"," +
                "\"endTime\":\"2026-03-26 09:00:00\"," +
                "\"chargingEnergy\":25.5," +
                "\"chargingDuration\":60," +
                "\"avgPower\":25.5," +
                "\"maxPower\":30.0," +
                "\"minPower\":20.0," +
                "\"startSoc\":20," +
                "\"endSoc\":80," +
                "\"electricityPrice\":1.2," +
                "\"province\":\"Beijing\"," +
                "\"city\":\"Beijing\"," +
                "\"district\":\"Chaoyang\"," +
                "\"vehicleType\":\"passenger\"," +
                "\"vehicleBrand\":\"BYD\"," +
                "\"userType\":\"personal\"," +
                "\"temperature\":18.0," +
                "\"latitude\":39.9," +
                "\"longitude\":116.4" +
                "}")
                .getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/data/upload")
                .file(file)
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/audit/logs")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.resource == '/api/data/simulate')]").isNotEmpty())
            .andExpect(jsonPath("$.data[?(@.resource == '/api/data/upload')]").isNotEmpty());
    }

    private String login(String username, String password) throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
            .path("data")
            .path("token")
            .asText();
        assertFalse(token.isEmpty());
        return token;
    }
}
