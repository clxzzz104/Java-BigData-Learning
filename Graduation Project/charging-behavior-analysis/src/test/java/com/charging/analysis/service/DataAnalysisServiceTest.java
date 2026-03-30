package com.charging.analysis.service;

import com.charging.analysis.model.ChargingEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DataAnalysisServiceTest {

    @Autowired
    private DataAnalysisService dataAnalysisService;

    private List<ChargingEvent> testEvents;

    @BeforeEach
    void setUp() {
        testEvents = new ArrayList<>();
        
        for (int i = 0; i < 100; i++) {
            ChargingEvent event = ChargingEvent.builder()
                .eventId("TEST" + String.format("%04d", i))
                .stationId("ST" + String.format("%03d", i % 10))
                .vehicleId("VH" + String.format("%05d", i))
                .startTime(LocalDateTime.now().minusHours(i))
                .endTime(LocalDateTime.now().minusHours(i).plusMinutes(60 + i % 60))
                .chargingEnergy(20.0 + i % 30)
                .chargingDuration(60 + i % 60)
                .avgPower(15.0 + i % 10)
                .maxPower(20.0 + i % 10)
                .minPower(10.0 + i % 5)
                .startSoc(20 + i % 30)
                .endSoc(70 + i % 20)
                .electricityPrice(1.0 + i % 5 * 0.1)
                .province(i % 2 == 0 ? "北京市" : "上海市")
                .city(i % 2 == 0 ? "北京市" : "上海市")
                .district(i % 3 == 0 ? "朝阳区" : (i % 3 == 1 ? "海淀区" : "西城区"))
                .vehicleType(i % 3 == 0 ? "乘用车" : "商用车")
                .vehicleBrand(i % 4 == 0 ? "比亚迪" : (i % 4 == 1 ? "特斯拉" : (i % 4 == 2 ? "蔚来" : "小鹏")))
                .userType(i % 2 == 0 ? "个人" : "企业")
                .temperature(20.0 + i % 15)
                .latitude(39.9 + i * 0.001)
                .longitude(116.4 + i * 0.001)
                .build();
            
            event.calculateDerivedFields();
            testEvents.add(event);
        }
        
        dataAnalysisService.addEvents(testEvents);
    }

    @Test
    void testGetOverviewStatistics() {
        Map<String, Object> stats = dataAnalysisService.getOverviewStatistics();
        
        assertNotNull(stats);
        assertTrue((Long) stats.get("totalEvents") >= 100);
        assertTrue((Double) stats.get("totalEnergy") > 0);
        assertTrue((Double) stats.get("avgDuration") > 0);
        assertTrue((Long) stats.get("provinceCount") >= 1);
        assertTrue((Long) stats.get("stationCount") >= 1);
    }

    @Test
    void testAnalyzeByTimeSlot() {
        List<com.charging.analysis.model.AnalysisResult> results = dataAnalysisService.analyzeByTimeSlot();
        
        assertNotNull(results);
        assertFalse(results.isEmpty());
        
        for (com.charging.analysis.model.AnalysisResult result : results) {
            assertNotNull(result.getDimension());
            assertNotNull(result.getDimensionValue());
            assertTrue(result.getTotalEnergy() > 0);
            assertTrue(result.getChargingCount() > 0);
        }
    }

    @Test
    void testAnalyzeByProvince() {
        List<com.charging.analysis.model.AnalysisResult> results = dataAnalysisService.analyzeByProvince();
        
        assertNotNull(results);
        assertFalse(results.isEmpty());
        
        boolean hasBeijing = results.stream()
            .anyMatch(r -> "北京市".equals(r.getDimensionValue()));
        boolean hasShanghai = results.stream()
            .anyMatch(r -> "上海市".equals(r.getDimensionValue()));
        
        assertTrue(hasBeijing || hasShanghai);
    }

    @Test
    void testAnalyzeByVehicleType() {
        List<com.charging.analysis.model.AnalysisResult> results = dataAnalysisService.analyzeByVehicleType();
        
        assertNotNull(results);
        assertFalse(results.isEmpty());
        
        boolean hasPassenger = results.stream()
            .anyMatch(r -> "乘用车".equals(r.getDimensionValue()));
        boolean hasCommercial = results.stream()
            .anyMatch(r -> "商用车".equals(r.getDimensionValue()));
        
        assertTrue(hasPassenger || hasCommercial);
    }

    @Test
    void testAnalyzeByUserType() {
        List<com.charging.analysis.model.AnalysisResult> results = dataAnalysisService.analyzeByUserType();
        
        assertNotNull(results);
        assertFalse(results.isEmpty());
        
        boolean hasPersonal = results.stream()
            .anyMatch(r -> "个人".equals(r.getDimensionValue()));
        boolean hasEnterprise = results.stream()
            .anyMatch(r -> "企业".equals(r.getDimensionValue()));
        
        assertTrue(hasPersonal || hasEnterprise);
    }

    @Test
    void testGetHourlyDistribution() {
        List<Map<String, Object>> distribution = dataAnalysisService.getHourlyDistribution();
        
        assertNotNull(distribution);
        assertFalse(distribution.isEmpty());
        
        for (Map<String, Object> item : distribution) {
            assertTrue(item.containsKey("hour"));
            assertTrue(item.containsKey("energy"));
        }
    }

    @Test
    void testGetDailyTrend() {
        List<Map<String, Object>> trend = dataAnalysisService.getDailyTrend(7);
        
        assertNotNull(trend);
        
        for (Map<String, Object> item : trend) {
            assertTrue(item.containsKey("date"));
            assertTrue(item.containsKey("energy"));
        }
    }
}