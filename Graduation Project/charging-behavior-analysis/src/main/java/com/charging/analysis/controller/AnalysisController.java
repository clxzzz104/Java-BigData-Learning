package com.charging.analysis.controller;

import com.charging.analysis.config.BigDataAnalysisConfig;
import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.model.AnalysisResult;
import com.charging.analysis.model.ApiResponse;
import com.charging.analysis.model.ChargingEvent;
import com.charging.analysis.service.DataAnalysisService;
import com.charging.analysis.service.bigdata.SparkAnalysisService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final DataAnalysisService dataAnalysisService;
    private final SparkAnalysisService sparkAnalysisService;
    private final ClusterConfig clusterConfig;
    private final BigDataAnalysisConfig bigDataAnalysisConfig;

    public AnalysisController(DataAnalysisService dataAnalysisService,
                              SparkAnalysisService sparkAnalysisService,
                              ClusterConfig clusterConfig,
                              BigDataAnalysisConfig bigDataAnalysisConfig) {
        this.dataAnalysisService = dataAnalysisService;
        this.sparkAnalysisService = sparkAnalysisService;
        this.clusterConfig = clusterConfig;
        this.bigDataAnalysisConfig = bigDataAnalysisConfig;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> getOverview(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.getOverviewStatistics());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.getOverviewStatistics(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/time-slot")
    public ApiResponse<List<AnalysisResult>> analyzeByTimeSlot(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByTimeSlot());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByTimeSlot(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/province")
    public ApiResponse<List<AnalysisResult>> analyzeByProvince(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByProvince());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByProvince(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/city")
    public ApiResponse<List<AnalysisResult>> analyzeByCity(@RequestParam(required = false) String dt,
                                                           @RequestParam(required = false) String province) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByCity());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByCity(queryDt, province),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/vehicle-type")
    public ApiResponse<List<AnalysisResult>> analyzeByVehicleType(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByVehicleType());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByVehicleType(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/user-type")
    public ApiResponse<List<AnalysisResult>> analyzeByUserType(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByUserType());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByUserType(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/vehicle-brand")
    public ApiResponse<List<AnalysisResult>> analyzeByVehicleBrand(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByVehicleBrand());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByVehicleBrand(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/season")
    public ApiResponse<List<AnalysisResult>> analyzeBySeason(@RequestParam(required = false) String startDate,
                                                             @RequestParam(required = false) String endDate) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeBySeason());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(endDate);
        return ApiResponse.success(
            sparkAnalysisService.analyzeBySeason(startDate, queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/holiday")
    public ApiResponse<List<AnalysisResult>> analyzeByHoliday(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.analyzeByHoliday());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeByHoliday(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/hourly-distribution")
    public ApiResponse<List<Map<String, Object>>> getHourlyDistribution(@RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.getHourlyDistribution());
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.analyzeHourlyDistribution(queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/daily-trend")
    public ApiResponse<List<Map<String, Object>>> getDailyTrend(@RequestParam(defaultValue = "7") int days,
                                                                @RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            return ApiResponse.success(dataAnalysisService.getDailyTrend(days));
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.getDailyTrend(days, queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    @GetMapping("/events")
    public ApiResponse<List<ChargingEvent>> getEvents(@RequestParam(defaultValue = "100") int limit,
                                                      @RequestParam(required = false) String dt) {
        if (!clusterConfig.isBigDataMode()) {
            List<ChargingEvent> events = dataAnalysisService.getEvents();
            if (events.size() > limit) {
                events = events.subList(events.size() - limit, events.size());
            }
            return ApiResponse.success(events);
        }

        String queryDt = sparkAnalysisService.resolveQueryDt(dt);
        return ApiResponse.success(
            sparkAnalysisService.getRecentEvents(limit, queryDt),
            bigDataMeta(queryDt, bigDataAnalysisConfig.qualifiedDwdTable())
        );
    }

    private Map<String, Object> bigDataMeta(String queryDt, String tableName) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("source", "bigdata");
        meta.put("queryDt", queryDt);
        meta.put("tableName", tableName);
        return meta;
    }
}
