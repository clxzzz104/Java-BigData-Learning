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
public class ChargingStation implements Serializable {
    
    private static final long serialVersionUID = 1L;

    private String stationId;
    private String stationName;
    private String province;
    private String city;
    private String district;
    private String address;
    private Double latitude;
    private Double longitude;
    private Integer totalPiles;
    private Integer availablePiles;
    private String status;
    private String operator;
}