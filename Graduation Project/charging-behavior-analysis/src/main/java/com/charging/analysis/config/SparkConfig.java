package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "spark")
public class SparkConfig {
    private String master;
    private String deployMode;
    private String appName;
    private String executorMemory;
    private String driverMemory;
    private Integer numExecutors;
    private Integer executorCores;
    private String sparkSqlWarehouseDir;
    private String eventLogDir;
    private Integer yarnMaxAppAttempts = 1;
}
