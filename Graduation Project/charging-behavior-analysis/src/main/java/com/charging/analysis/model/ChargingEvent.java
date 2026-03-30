package com.charging.analysis.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargingEvent implements Serializable {
    
    private static final long serialVersionUID = 1L;

    @JsonProperty("event_id")
    private String eventId;

    @JsonProperty("station_id")
    private String stationId;

    @JsonProperty("vehicle_id")
    private String vehicleId;

    @JsonProperty("start_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    @JsonProperty("end_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @JsonProperty("charging_energy")
    private Double chargingEnergy;

    @JsonProperty("charging_duration")
    private Integer chargingDuration;

    @JsonProperty("avg_power")
    private Double avgPower;

    @JsonProperty("max_power")
    private Double maxPower;

    @JsonProperty("min_power")
    private Double minPower;

    @JsonProperty("start_soc")
    private Integer startSoc;

    @JsonProperty("end_soc")
    private Integer endSoc;

    @JsonProperty("electricity_price")
    private Double electricityPrice;

    private String province;
    private String city;
    private String district;

    @JsonProperty("vehicle_type")
    private String vehicleType;

    @JsonProperty("vehicle_brand")
    private String vehicleBrand;

    @JsonProperty("user_type")
    private String userType;

    private Double temperature;
    private Double latitude;
    private Double longitude;

    @JsonProperty("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    private String timeSlot;
    private Boolean isHoliday;
    private String season;
    private String dt;

    public void calculateDerivedFields() {
        if (startTime != null) {
            int hour = startTime.getHour();
            if ((hour >= 7 && hour <= 10) || (hour >= 17 && hour <= 20)) {
                this.timeSlot = "峰";
            } else if (hour >= 0 && hour <= 6 || hour >= 22 && hour <= 23) {
                this.timeSlot = "谷";
            } else {
                this.timeSlot = "平";
            }

            int dayOfWeek = startTime.getDayOfWeek().getValue();
            this.isHoliday = (dayOfWeek == 6 || dayOfWeek == 7);

            int month = startTime.getMonthValue();
            if (month >= 3 && month <= 5) {
                this.season = "春季";
            } else if (month >= 6 && month <= 8) {
                this.season = "夏季";
            } else if (month >= 9 && month <= 11) {
                this.season = "秋季";
            } else {
                this.season = "冬季";
            }

            this.dt = startTime.toLocalDate().toString();
        }
        
        if (updateTime == null) {
            this.updateTime = LocalDateTime.now();
        }
    }
}