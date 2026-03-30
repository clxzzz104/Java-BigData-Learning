package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hudi")
public class HudiConfig {
    private String tableBasePath;
    private String tableName;
    private String recordKey;
    private String partitionPath;
    private String precombineKey;
    private String tableType;
    private String operation;
    private Integer parallelism;
    private Boolean hiveSyncEnabled;
    private String hiveDatabase;
    private String hiveTable;
}