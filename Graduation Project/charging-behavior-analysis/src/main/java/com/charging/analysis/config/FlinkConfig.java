package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "flink")
public class FlinkConfig {
    private String jobmanagerRpcAddress;
    private Integer jobmanagerRpcPort;
    private String jobmanagerMemory;
    private String taskmanagerMemory;
    private Integer taskmanagerSlots;
    private Integer parallelism;
    private Long checkpointInterval;
    private Long checkpointTimeout;
    private String checkpointDir;
    private String savepointDir;
    private String haStorageDir;
    private String webUiUrl;
}