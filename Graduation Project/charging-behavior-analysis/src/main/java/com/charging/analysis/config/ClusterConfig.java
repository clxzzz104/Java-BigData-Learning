package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "cluster")
public class ClusterConfig {
    private String mode;
    private Boolean enabled;
    private String masterHost;
    private String slave1Host;
    private String slave2Host;
    private String jobControl = "external";
    
    public boolean isBigDataMode() {
        return "bigdata".equalsIgnoreCase(mode) && Boolean.TRUE.equals(enabled);
    }

    public boolean isExternalJobControl() {
        return !"spring".equalsIgnoreCase(jobControl);
    }
}
