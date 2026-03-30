package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hadoop")
public class HadoopConfig {
    private String nameservices;
    private String hdfsUri;
    private String user;
    private Integer replication;
    private String coreSitePath;
    private String hdfsSitePath;
}