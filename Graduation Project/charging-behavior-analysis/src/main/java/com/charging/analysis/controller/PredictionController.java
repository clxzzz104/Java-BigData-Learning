package com.charging.analysis.controller;

import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.service.PredictionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/prediction")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @GetMapping("/daily")
    public ApiResponse<Map<String, Object>> predictDaily(@RequestParam(defaultValue = "Beijing") String province,
                                                         @RequestParam(defaultValue = "7") int days) {
        return ApiResponse.success(
            predictionService.predictDailyEnergy(province, days),
            predictionMeta("simulation")
        );
    }

    @GetMapping("/hourly")
    public ApiResponse<Map<String, Object>> predictHourly(@RequestParam(defaultValue = "ST001") String stationId,
                                                          @RequestParam(defaultValue = "24") int hours) {
        return ApiResponse.success(
            predictionService.predictHourlyEnergy(stationId, hours),
            predictionMeta("simulation")
        );
    }

    @GetMapping("/weekly")
    public ApiResponse<Map<String, Object>> predictWeekly(@RequestParam(defaultValue = "Beijing") String province) {
        return ApiResponse.success(
            predictionService.predictWeeklyTrend(province),
            predictionMeta("simulation")
        );
    }

    @GetMapping("/station-load")
    public ApiResponse<Map<String, Object>> predictStationLoad(@RequestParam(defaultValue = "ST001") String stationId) {
        return ApiResponse.success(
            predictionService.predictStationLoad(stationId),
            predictionMeta("simulation")
        );
    }

    @GetMapping({"/model-metrics", "/metrics"})
    public ApiResponse<Map<String, Object>> getModelMetrics() {
        return ApiResponse.success(
            predictionService.getModelMetrics(),
            predictionMeta("simulation")
        );
    }

    private Map<String, Object> predictionMeta(String source) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("source", source);
        return meta;
    }
}
