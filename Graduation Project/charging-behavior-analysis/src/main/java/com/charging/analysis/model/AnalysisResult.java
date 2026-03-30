package com.charging.analysis.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResult implements Serializable {
    
    private static final long serialVersionUID = 1L;

    private String dimension;
    private String dimensionValue;
    private Double totalEnergy;
    private Integer chargingCount;
    private Double avgDuration;
    private Double avgPower;
    private Double avgEnergy;
}