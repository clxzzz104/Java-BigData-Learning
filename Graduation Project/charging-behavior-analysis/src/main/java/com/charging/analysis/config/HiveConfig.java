package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hive")
public class HiveConfig {
    private String metastoreUri;
    private String jdbcUrl;
    private String driverClass;
    private String database;
    private String warehouseDir;
    private String username;
    private String password;
}
