package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "analysis.bigdata")
public class BigDataAnalysisConfig {

    private String database = "charging_analysis";
    private String odsTable = "charging_ods";
    private String dwdTable = "dwd_charging_event";
    private String predictionTable = "ads_charging_prediction";

    public String qualifiedDwdTable() {
        return qualify(dwdTable);
    }

    public String qualifiedOdsTable() {
        return qualify(odsTable);
    }

    public String qualifiedPredictionTable() {
        return qualify(predictionTable);
    }

    private String qualify(String tableName) {
        if (tableName == null || tableName.trim().isEmpty()) {
            return tableName;
        }
        if (tableName.contains(".")) {
            return tableName;
        }
        return database + "." + tableName;
    }
}
