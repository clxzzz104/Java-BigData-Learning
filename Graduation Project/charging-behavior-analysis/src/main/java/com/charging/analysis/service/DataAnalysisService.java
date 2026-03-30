package com.charging.analysis.service;

import com.charging.analysis.model.AnalysisResult;
import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DataAnalysisService {

    private final LocalEventStoreService localEventStoreService;

    public DataAnalysisService(LocalEventStoreService localEventStoreService) {
        this.localEventStoreService = localEventStoreService;
    }

    public void addEvent(ChargingEvent event) {
        localEventStoreService.addEvent(event);
    }

    public void addEvents(List<ChargingEvent> events) {
        localEventStoreService.addEvents(events);
    }

    public List<ChargingEvent> getEvents() {
        return localEventStoreService.snapshot();
    }

    public List<ChargingEvent> getEventsByTimeRange(LocalDateTime start, LocalDateTime end) {
        LocalDateTime from = start;
        LocalDateTime to = end;
        if (from != null && to != null && from.isAfter(to)) {
            LocalDateTime tmp = from;
            from = to;
            to = tmp;
        }

        final LocalDateTime startBoundary = from;
        final LocalDateTime endBoundary = to;
        return localEventStoreService.snapshot().stream()
            .filter(e -> e.getStartTime() != null)
            .filter(e -> startBoundary == null || !e.getStartTime().isBefore(startBoundary))
            .filter(e -> endBoundary == null || !e.getStartTime().isAfter(endBoundary))
            .collect(Collectors.toList());
    }

    public List<AnalysisResult> analyzeByTimeSlot() {
        return analyzeByDimension("time_slot", ChargingEvent::getTimeSlot);
    }

    public List<AnalysisResult> analyzeByProvince() {
        return analyzeByDimension("province", ChargingEvent::getProvince);
    }

    public List<AnalysisResult> analyzeByCity() {
        return analyzeByDimension("city", ChargingEvent::getCity);
    }

    public List<AnalysisResult> analyzeByVehicleType() {
        return analyzeByDimension("vehicle_type", ChargingEvent::getVehicleType);
    }

    public List<AnalysisResult> analyzeByUserType() {
        return analyzeByDimension("user_type", ChargingEvent::getUserType);
    }

    public List<AnalysisResult> analyzeByVehicleBrand() {
        return analyzeByDimension("vehicle_brand", ChargingEvent::getVehicleBrand);
    }

    public List<AnalysisResult> analyzeBySeason() {
        return analyzeByDimension("season", ChargingEvent::getSeason);
    }

    public List<AnalysisResult> analyzeByHoliday() {
        Map<Boolean, List<ChargingEvent>> grouped = localEventStoreService.snapshot().stream()
            .filter(e -> e.getIsHoliday() != null)
            .collect(Collectors.groupingBy(ChargingEvent::getIsHoliday));

        return grouped.entrySet().stream()
            .map(entry -> buildResult("holiday", entry.getKey() ? "holiday" : "workday", entry.getValue()))
            .sorted(Comparator.comparingDouble(AnalysisResult::getTotalEnergy).reversed())
            .collect(Collectors.toList());
    }

    public Map<String, Object> getOverviewStatistics() {
        List<ChargingEvent> events = localEventStoreService.snapshot();
        Map<String, Object> stats = new HashMap<>();

        stats.put("totalEvents", (long) events.size());
        stats.put("totalEnergy", events.stream().mapToDouble(e -> safeDouble(e.getChargingEnergy())).sum());
        stats.put("avgDuration", events.stream().mapToInt(e -> safeInt(e.getChargingDuration())).average().orElse(0));
        stats.put("avgPower", events.stream().mapToDouble(e -> safeDouble(e.getAvgPower())).average().orElse(0));
        stats.put("avgEnergy", events.stream().mapToDouble(e -> safeDouble(e.getChargingEnergy())).average().orElse(0));

        stats.put("provinceCount", events.stream().map(ChargingEvent::getProvince).filter(Objects::nonNull).distinct().count());
        stats.put("cityCount", events.stream().map(ChargingEvent::getCity).filter(Objects::nonNull).distinct().count());
        stats.put("stationCount", events.stream().map(ChargingEvent::getStationId).filter(Objects::nonNull).distinct().count());
        stats.put("vehicleCount", events.stream().map(ChargingEvent::getVehicleId).filter(Objects::nonNull).distinct().count());

        return stats;
    }

    public List<Map<String, Object>> getHourlyDistribution() {
        Map<Integer, Double> hourlyEnergy = localEventStoreService.snapshot().stream()
            .filter(e -> e.getStartTime() != null)
            .collect(Collectors.groupingBy(
                e -> e.getStartTime().getHour(),
                Collectors.summingDouble(e -> safeDouble(e.getChargingEnergy()))
            ));

        return hourlyEnergy.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(entry -> {
                Map<String, Object> item = new HashMap<>();
                item.put("hour", entry.getKey());
                item.put("energy", entry.getValue());
                return item;
            })
            .collect(Collectors.toList());
    }

    public List<Map<String, Object>> getDailyTrend(int days) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusDays(days);

        Map<String, Double> dailyEnergy = localEventStoreService.snapshot().stream()
            .filter(e -> e.getStartTime() != null)
            .filter(e -> e.getStartTime().isAfter(start))
            .collect(Collectors.groupingBy(
                e -> e.getStartTime().toLocalDate().toString(),
                Collectors.summingDouble(e -> safeDouble(e.getChargingEnergy()))
            ));

        return dailyEnergy.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(entry -> {
                Map<String, Object> item = new HashMap<>();
                item.put("date", entry.getKey());
                item.put("energy", entry.getValue());
                return item;
            })
            .collect(Collectors.toList());
    }

    private List<AnalysisResult> analyzeByDimension(String dimension, Function<ChargingEvent, String> keyExtractor) {
        Map<String, List<ChargingEvent>> grouped = localEventStoreService.snapshot().stream()
            .map(event -> new EventGroupPair(keyExtractor.apply(event), event))
            .filter(pair -> pair.key != null)
            .collect(Collectors.groupingBy(pair -> pair.key, Collectors.mapping(pair -> pair.event, Collectors.toList())));

        return grouped.entrySet().stream()
            .map(entry -> buildResult(dimension, entry.getKey(), entry.getValue()))
            .sorted(Comparator.comparingDouble(AnalysisResult::getTotalEnergy).reversed())
            .collect(Collectors.toList());
    }

    private AnalysisResult buildResult(String dimension, String dimensionValue, List<ChargingEvent> events) {
        return AnalysisResult.builder()
            .dimension(dimension)
            .dimensionValue(dimensionValue)
            .totalEnergy(events.stream().mapToDouble(e -> safeDouble(e.getChargingEnergy())).sum())
            .chargingCount(events.size())
            .avgDuration(events.stream().mapToInt(e -> safeInt(e.getChargingDuration())).average().orElse(0))
            .avgPower(events.stream().mapToDouble(e -> safeDouble(e.getAvgPower())).average().orElse(0))
            .avgEnergy(events.stream().mapToDouble(e -> safeDouble(e.getChargingEnergy())).average().orElse(0))
            .build();
    }

    private double safeDouble(Double value) {
        return value == null ? 0.0 : value;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private static class EventGroupPair {
        private final String key;
        private final ChargingEvent event;

        private EventGroupPair(String key, ChargingEvent event) {
            this.key = key;
            this.event = event;
        }
    }
}
