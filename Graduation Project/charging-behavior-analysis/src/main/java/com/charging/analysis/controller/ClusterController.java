package com.charging.analysis.controller;

import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.service.bigdata.FlinkStreamService;
import com.charging.analysis.service.cluster.ClusterStatusService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/cluster")
public class ClusterController {

    private final ClusterConfig clusterConfig;
    private final ClusterStatusService clusterStatusService;
    private final FlinkStreamService flinkStreamService;

    public ClusterController(ClusterConfig clusterConfig,
                             ClusterStatusService clusterStatusService,
                             FlinkStreamService flinkStreamService) {
        this.clusterConfig = clusterConfig;
        this.clusterStatusService = clusterStatusService;
        this.flinkStreamService = flinkStreamService;
    }

    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> getClusterStatus() {
        return ApiResponse.success(clusterStatusService.getClusterStatus());
    }

    @GetMapping("/test/hdfs")
    public ApiResponse<Map<String, Object>> testHdfsConnection() {
        return ApiResponse.success(clusterStatusService.checkHdfsStatus());
    }

    @GetMapping("/test/kafka")
    public ApiResponse<Map<String, Object>> testKafkaConnection() {
        return ApiResponse.success(clusterStatusService.checkKafkaStatus());
    }

    @GetMapping("/test/hive")
    public ApiResponse<Map<String, Object>> testHiveConnection() {
        return ApiResponse.success(clusterStatusService.checkHiveStatus());
    }

    @GetMapping("/test/spark")
    public ApiResponse<Map<String, Object>> testSparkConnection() {
        return ApiResponse.success(clusterStatusService.checkSparkStatus());
    }

    @GetMapping("/test/flink")
    public ApiResponse<Map<String, Object>> testFlinkConnection() {
        return ApiResponse.success(clusterStatusService.checkFlinkStatus());
    }

    @GetMapping("/test/all")
    public ApiResponse<Map<String, Object>> testAllConnections() {
        @SuppressWarnings("unchecked")
        Map<String, Object> components = (Map<String, Object>) clusterStatusService.getClusterStatus().get("components");
        return ApiResponse.success(components == null ? new LinkedHashMap<String, Object>() : components);
    }

    @PostMapping("/flink/start")
    public ApiResponse<String> startFlinkJob() {
        if (clusterConfig.isExternalJobControl()) {
            return ApiResponse.success("Flink jobs are externally managed", "external_managed");
        }

        flinkStreamService.startStreamingJob();
        return ApiResponse.success("Flink streaming job started", "running");
    }

    @PostMapping("/flink/stop")
    public ApiResponse<String> stopFlinkJob() {
        if (clusterConfig.isExternalJobControl()) {
            return ApiResponse.success("Flink jobs are externally managed", "external_managed");
        }

        flinkStreamService.stopStreamingJob();
        return ApiResponse.success("Flink streaming job stopped", "stopped");
    }

    @GetMapping("/flink/status")
    public ApiResponse<String> getFlinkJobStatus() {
        if (clusterConfig.isExternalJobControl()) {
            return ApiResponse.success("external_managed");
        }
        return ApiResponse.success(flinkStreamService.getJobStatus());
    }
}
