package com.charging.analysis.controller;

import com.charging.analysis.model.AnalysisResult;
import com.charging.analysis.service.KafkaProducerService;
import com.charging.analysis.service.LocalEventStoreService;
import com.charging.analysis.service.bigdata.FlinkStreamService;
import com.charging.analysis.service.bigdata.HudiStorageService;
import com.charging.analysis.service.bigdata.SparkAnalysisService;
import com.charging.analysis.service.cluster.ClusterStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "cluster.mode=bigdata",
    "cluster.enabled=true",
    "cluster.job-control=external",
    "simulation.enabled=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class BigDataModeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LocalEventStoreService localEventStoreService;

    @MockBean
    private SparkAnalysisService sparkAnalysisService;

    @MockBean
    private ClusterStatusService clusterStatusService;

    @MockBean
    private KafkaProducerService kafkaProducerService;

    @MockBean
    private HudiStorageService hudiStorageService;

    @MockBean
    private FlinkStreamService flinkStreamService;

    @Test
    void bigDataAnalysisShouldUseSparkResultsAndExposeQueryMeta() throws Exception {
        AnalysisResult peak = AnalysisResult.builder()
            .dimension("time_slot")
            .dimensionValue("peak")
            .totalEnergy(188.5)
            .chargingCount(6)
            .avgDuration(42.0)
            .avgPower(24.8)
            .avgEnergy(31.4)
            .build();

        when(sparkAnalysisService.resolveQueryDt(null)).thenReturn("2026-03-30");
        when(sparkAnalysisService.analyzeByTimeSlot("2026-03-30")).thenReturn(Collections.singletonList(peak));

        mockMvc.perform(get("/api/analysis/time-slot"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data[0].dimensionValue").value("peak"))
            .andExpect(jsonPath("$.meta.source").value("bigdata"))
            .andExpect(jsonPath("$.meta.queryDt").value("2026-03-30"))
            .andExpect(jsonPath("$.meta.tableName").value("charging_analysis.dwd_charging_event"));

        verify(sparkAnalysisService).analyzeByTimeSlot("2026-03-30");
    }

    @Test
    void bigDataSimulationShouldQueueEventsWithoutWritingIntoLocalStore() throws Exception {
        int before = localEventStoreService.snapshot().size();

        mockMvc.perform(post("/api/data/simulate").param("count", "3"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.message").value("Simulation queued to Kafka"))
            .andExpect(jsonPath("$.meta.source").value("bigdata"))
            .andExpect(jsonPath("$.meta.processingMode").value("async"));

        assertEquals(before, localEventStoreService.snapshot().size());
        verify(kafkaProducerService, atLeast(3)).sendChargingEvent(any());
    }

    @Test
    void systemStatusShouldUseClusterSummaryInBigDataMode() throws Exception {
        Map<String, Object> hdfs = component("online", "HDFS connection successful");
        Map<String, Object> kafka = component("online", "Kafka connection successful");
        Map<String, Object> hive = component("online", "Hive connection successful");
        Map<String, Object> spark = component("online", "Spark query service available");
        Map<String, Object> flink = component("external_managed", "Flink jobs are managed outside Spring Boot");
        Map<String, Object> hudi = component("online", "Hudi storage is reachable");

        Map<String, Object> clusterStatus = new LinkedHashMap<>();
        clusterStatus.put("clusterMode", "bigdata");
        clusterStatus.put("isBigDataMode", true);
        clusterStatus.put("components", new LinkedHashMap<String, Object>() {{
            put("hdfs", hdfs);
            put("kafka", kafka);
            put("hive", hive);
            put("spark", spark);
            put("flink", flink);
            put("hudi", hudi);
        }});

        when(clusterStatusService.getClusterStatus()).thenReturn(clusterStatus);
        when(clusterStatusService.getComponentStateSummary()).thenReturn(new LinkedHashMap<String, String>() {{
            put("hdfs", "online");
            put("kafka", "online");
            put("hive", "online");
            put("spark", "online");
            put("flink", "external_managed");
            put("hudi", "online");
        }});

        mockMvc.perform(get("/api/system/status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.runtimeMode").value("bigdata"))
            .andExpect(jsonPath("$.data.components.flink").value("external_managed"))
            .andExpect(jsonPath("$.data.components.hdfs").value("online"))
            .andExpect(jsonPath("$.data.components.spark").value("online"));
    }

    @Test
    void clusterFlinkStartShouldReportExternalManagementByDefault() throws Exception {
        mockMvc.perform(post("/api/cluster/flink/start"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data").value("external_managed"))
            .andExpect(jsonPath("$.message").value("Flink jobs are externally managed"));
    }

    private Map<String, Object> component(String status, String message) {
        Map<String, Object> component = new LinkedHashMap<>();
        component.put("status", status);
        component.put("message", message);
        return component;
    }
}
