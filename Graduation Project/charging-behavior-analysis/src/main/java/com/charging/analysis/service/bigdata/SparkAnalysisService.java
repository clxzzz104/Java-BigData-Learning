package com.charging.analysis.service.bigdata;

import com.charging.analysis.config.BigDataAnalysisConfig;
import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.config.HiveConfig;
import com.charging.analysis.config.SparkConfig;
import com.charging.analysis.model.AnalysisResult;
import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class SparkAnalysisService {

    private final SparkConfig sparkConfig;
    private final ClusterConfig clusterConfig;
    private final HiveConfig hiveConfig;
    private final BigDataAnalysisConfig bigDataAnalysisConfig;

    private SparkSession spark;

    public SparkAnalysisService(SparkConfig sparkConfig,
                                ClusterConfig clusterConfig,
                                HiveConfig hiveConfig,
                                BigDataAnalysisConfig bigDataAnalysisConfig) {
        this.sparkConfig = sparkConfig;
        this.clusterConfig = clusterConfig;
        this.hiveConfig = hiveConfig;
        this.bigDataAnalysisConfig = bigDataAnalysisConfig;
    }

    @PostConstruct
    public void init() {
        if (!clusterConfig.isBigDataMode()) {
            log.info("Running in simulation mode, Spark analysis service disabled");
            return;
        }

        try {
            spark = SparkSession.builder()
                .appName(sparkConfig.getAppName() + "-Analysis")
                .master(sparkConfig.getMaster())
                .config("spark.submit.deployMode", sparkConfig.getDeployMode())
                .config("spark.serializer", "org.apache.spark.serializer.KryoSerializer")
                .config("spark.driver.memory", sparkConfig.getDriverMemory())
                .config("spark.executor.memory", sparkConfig.getExecutorMemory())
                .config("spark.executor.instances", String.valueOf(sparkConfig.getNumExecutors()))
                .config("spark.executor.cores", String.valueOf(sparkConfig.getExecutorCores()))
                .config("spark.sql.warehouse.dir", sparkConfig.getSparkSqlWarehouseDir())
                .config("hive.metastore.uris", hiveConfig.getMetastoreUri())
                .enableHiveSupport()
                .getOrCreate();

            spark.sparkContext().setLogLevel("WARN");
            log.info("SparkSession initialized successfully for analysis");
        } catch (Exception e) {
            log.error("Failed to initialize SparkSession: {}", e.getMessage(), e);
        }
    }

    public String resolveQueryDt(String requestedDt) {
        if (requestedDt != null && !requestedDt.trim().isEmpty()) {
            return requestedDt.trim();
        }
        String latestDt = getLatestAvailableDt();
        if (latestDt != null && !latestDt.trim().isEmpty()) {
            return latestDt;
        }
        return LocalDate.now().toString();
    }

    public String getLatestAvailableDt() {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return null;
        }

        try {
            String sql = "SELECT MAX(dt) AS latest_dt FROM " + bigDataAnalysisConfig.qualifiedDwdTable();
            List<Row> rows = spark.sql(sql).collectAsList();
            if (rows.isEmpty()) {
                return null;
            }

            Object value = rows.get(0).get(0);
            return value == null ? null : String.valueOf(value);
        } catch (Exception e) {
            log.warn("Unable to resolve latest query dt: {}", e.getMessage());
            return null;
        }
    }

    public Map<String, Object> getOverviewStatistics(String requestedDt) {
        Map<String, Object> stats = emptyOverview();
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return stats;
        }

        String dt = resolveQueryDt(requestedDt);
        try {
            String sql = String.format(
                "SELECT " +
                    "COUNT(*) AS totalEvents, " +
                    "COALESCE(SUM(charging_energy), 0D) AS totalEnergy, " +
                    "COALESCE(AVG(charging_duration), 0D) AS avgDuration, " +
                    "COALESCE(AVG(avg_power), 0D) AS avgPower, " +
                    "COALESCE(AVG(charging_energy), 0D) AS avgEnergy, " +
                    "COUNT(DISTINCT province) AS provinceCount, " +
                    "COUNT(DISTINCT city) AS cityCount, " +
                    "COUNT(DISTINCT station_id) AS stationCount, " +
                    "COUNT(DISTINCT vehicle_id) AS vehicleCount " +
                "FROM %s WHERE dt = '%s'",
                bigDataAnalysisConfig.qualifiedDwdTable(),
                safeLiteral(dt)
            );

            List<Row> rows = spark.sql(sql).collectAsList();
            if (!rows.isEmpty()) {
                Row row = rows.get(0);
                stats.put("totalEvents", getLong(row, "totalEvents"));
                stats.put("totalEnergy", getDouble(row, "totalEnergy"));
                stats.put("avgDuration", getDouble(row, "avgDuration"));
                stats.put("avgPower", getDouble(row, "avgPower"));
                stats.put("avgEnergy", getDouble(row, "avgEnergy"));
                stats.put("provinceCount", getLong(row, "provinceCount"));
                stats.put("cityCount", getLong(row, "cityCount"));
                stats.put("stationCount", getLong(row, "stationCount"));
                stats.put("vehicleCount", getLong(row, "vehicleCount"));
            }
        } catch (Exception e) {
            log.error("Error querying overview statistics: {}", e.getMessage(), e);
        }

        return stats;
    }

    public List<AnalysisResult> analyzeByTimeSlot(String dt) {
        return runDimensionQuery(
            "time_slot",
            "time_slot",
            withDtFilter("GROUP BY time_slot ORDER BY totalEnergy DESC", dt)
        );
    }

    public List<AnalysisResult> analyzeByProvince(String dt) {
        return runDimensionQuery(
            "province",
            "province",
            withDtFilter("GROUP BY province ORDER BY totalEnergy DESC", dt)
        );
    }

    public List<AnalysisResult> analyzeByCity(String dt, String province) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return new ArrayList<>();
        }

        String queryDt = resolveQueryDt(dt);
        StringBuilder sql = new StringBuilder(baseMetricSelect("city", "city"));
        sql.append(" FROM ").append(bigDataAnalysisConfig.qualifiedDwdTable());
        sql.append(" WHERE dt = '").append(safeLiteral(queryDt)).append("'");
        if (province != null && !province.trim().isEmpty()) {
            sql.append(" AND province = '").append(safeLiteral(province.trim())).append("'");
        }
        sql.append(" GROUP BY city ORDER BY totalEnergy DESC");

        return convertToAnalysisResults(spark.sql(sql.toString()), "city");
    }

    public List<AnalysisResult> analyzeByVehicleType(String dt) {
        return runDimensionQuery(
            "vehicle_type",
            "vehicle_type",
            withDtFilter("GROUP BY vehicle_type ORDER BY totalEnergy DESC", dt)
        );
    }

    public List<AnalysisResult> analyzeByUserType(String dt) {
        return runDimensionQuery(
            "user_type",
            "user_type",
            withDtFilter("GROUP BY user_type ORDER BY totalEnergy DESC", dt)
        );
    }

    public List<AnalysisResult> analyzeByVehicleBrand(String dt) {
        return runDimensionQuery(
            "vehicle_brand",
            "vehicle_brand",
            withDtFilter("GROUP BY vehicle_brand ORDER BY totalEnergy DESC", dt)
        );
    }

    public List<AnalysisResult> analyzeBySeason(String startDate, String endDate) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return new ArrayList<>();
        }

        String resolvedEnd = resolveQueryDt(endDate);
        String resolvedStart = startDate;
        if (resolvedStart == null || resolvedStart.trim().isEmpty()) {
            resolvedStart = LocalDate.parse(resolvedEnd).minusDays(29).toString();
        } else {
            resolvedStart = resolvedStart.trim();
        }

        String sql = String.format(
            "%s FROM %s WHERE dt BETWEEN '%s' AND '%s' GROUP BY season ORDER BY totalEnergy DESC",
            baseMetricSelect("season", "season"),
            bigDataAnalysisConfig.qualifiedDwdTable(),
            safeLiteral(resolvedStart),
            safeLiteral(resolvedEnd)
        );

        return convertToAnalysisResults(spark.sql(sql), "season");
    }

    public List<AnalysisResult> analyzeByHoliday(String dt) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return new ArrayList<>();
        }

        String queryDt = resolveQueryDt(dt);
        String sql = String.format(
            "SELECT " +
                "CASE WHEN is_holiday THEN 'holiday' ELSE 'workday' END AS dimensionValue, " +
                "COALESCE(SUM(charging_energy), 0D) AS totalEnergy, " +
                "COUNT(*) AS chargingCount, " +
                "COALESCE(AVG(charging_duration), 0D) AS avgDuration, " +
                "COALESCE(AVG(avg_power), 0D) AS avgPower " +
            "FROM %s WHERE dt = '%s' GROUP BY is_holiday ORDER BY totalEnergy DESC",
            bigDataAnalysisConfig.qualifiedDwdTable(),
            safeLiteral(queryDt)
        );

        return convertToAnalysisResults(spark.sql(sql), "holiday");
    }

    public List<Map<String, Object>> analyzeHourlyDistribution(String dt) {
        List<Map<String, Object>> results = new ArrayList<>();
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return results;
        }

        String queryDt = resolveQueryDt(dt);
        String sql = String.format(
            "SELECT hour(start_time) AS hour, COALESCE(SUM(charging_energy), 0D) AS energy " +
            "FROM %s WHERE dt = '%s' GROUP BY hour(start_time) ORDER BY hour",
            bigDataAnalysisConfig.qualifiedDwdTable(),
            safeLiteral(queryDt)
        );

        for (Row row : spark.sql(sql).collectAsList()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("hour", getInt(row, "hour"));
            item.put("energy", getDouble(row, "energy"));
            results.add(item);
        }
        return results;
    }

    public List<Map<String, Object>> getDailyTrend(int days, String endDt) {
        List<Map<String, Object>> results = new ArrayList<>();
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return results;
        }

        String queryDt = resolveQueryDt(endDt);
        String sql = String.format(
            "SELECT dt AS date, COALESCE(SUM(charging_energy), 0D) AS energy " +
            "FROM %s WHERE dt <= '%s' GROUP BY dt ORDER BY dt DESC LIMIT %d",
            bigDataAnalysisConfig.qualifiedDwdTable(),
            safeLiteral(queryDt),
            days
        );

        List<Row> rows = spark.sql(sql).collectAsList();
        for (int i = rows.size() - 1; i >= 0; i--) {
            Row row = rows.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", valueAsString(row.getAs("date")));
            item.put("energy", getDouble(row, "energy"));
            results.add(item);
        }
        return results;
    }

    public List<ChargingEvent> getRecentEvents(int limit, String dt) {
        List<ChargingEvent> events = new ArrayList<>();
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return events;
        }

        String queryDt = resolveQueryDt(dt);
        String sql = String.format(
            "SELECT event_id, station_id, vehicle_id, start_time, end_time, charging_energy, charging_duration, " +
                "avg_power, max_power, min_power, start_soc, end_soc, electricity_price, province, city, district, " +
                "vehicle_type, vehicle_brand, user_type, temperature, latitude, longitude, update_time, time_slot, " +
                "is_holiday, season, dt " +
            "FROM %s WHERE dt = '%s' ORDER BY update_time DESC LIMIT %d",
            bigDataAnalysisConfig.qualifiedDwdTable(),
            safeLiteral(queryDt),
            limit
        );

        for (Row row : spark.sql(sql).collectAsList()) {
            events.add(ChargingEvent.builder()
                .eventId(valueAsString(row.getAs("event_id")))
                .stationId(valueAsString(row.getAs("station_id")))
                .vehicleId(valueAsString(row.getAs("vehicle_id")))
                .startTime(toLocalDateTime(row.getAs("start_time")))
                .endTime(toLocalDateTime(row.getAs("end_time")))
                .chargingEnergy(getDouble(row, "charging_energy"))
                .chargingDuration(getInt(row, "charging_duration"))
                .avgPower(getDouble(row, "avg_power"))
                .maxPower(getDouble(row, "max_power"))
                .minPower(getDouble(row, "min_power"))
                .startSoc(getInt(row, "start_soc"))
                .endSoc(getInt(row, "end_soc"))
                .electricityPrice(getDouble(row, "electricity_price"))
                .province(valueAsString(row.getAs("province")))
                .city(valueAsString(row.getAs("city")))
                .district(valueAsString(row.getAs("district")))
                .vehicleType(valueAsString(row.getAs("vehicle_type")))
                .vehicleBrand(valueAsString(row.getAs("vehicle_brand")))
                .userType(valueAsString(row.getAs("user_type")))
                .temperature(getDouble(row, "temperature"))
                .latitude(getDouble(row, "latitude"))
                .longitude(getDouble(row, "longitude"))
                .updateTime(toLocalDateTime(row.getAs("update_time")))
                .timeSlot(valueAsString(row.getAs("time_slot")))
                .isHoliday(getBoolean(row.getAs("is_holiday")))
                .season(valueAsString(row.getAs("season")))
                .dt(valueAsString(row.getAs("dt")))
                .build());
        }
        return events;
    }

    private List<AnalysisResult> runDimensionQuery(String selectField, String dimension, String suffix) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            return new ArrayList<>();
        }

        String sql = baseMetricSelect(selectField, "dimensionValue") +
            " FROM " + bigDataAnalysisConfig.qualifiedDwdTable() + " " + suffix;
        return convertToAnalysisResults(spark.sql(sql), dimension);
    }

    private String baseMetricSelect(String fieldName, String alias) {
        return "SELECT " +
            fieldName + " AS " + alias + ", " +
            "COALESCE(SUM(charging_energy), 0D) AS totalEnergy, " +
            "COUNT(*) AS chargingCount, " +
            "COALESCE(AVG(charging_duration), 0D) AS avgDuration, " +
            "COALESCE(AVG(avg_power), 0D) AS avgPower";
    }

    private String withDtFilter(String suffix, String requestedDt) {
        String dt = resolveQueryDt(requestedDt);
        return "WHERE dt = '" + safeLiteral(dt) + "' " + suffix;
    }

    private List<AnalysisResult> convertToAnalysisResults(Dataset<Row> dataset, String dimension) {
        List<AnalysisResult> results = new ArrayList<>();
        for (Row row : dataset.collectAsList()) {
            long count = getLong(row, "chargingCount");
            double totalEnergy = getDouble(row, "totalEnergy");
            AnalysisResult result = AnalysisResult.builder()
                .dimension(dimension)
                .dimensionValue(valueAsString(row.getAs("dimensionValue")))
                .totalEnergy(totalEnergy)
                .chargingCount((int) count)
                .avgDuration(getDouble(row, "avgDuration"))
                .avgPower(getDouble(row, "avgPower"))
                .avgEnergy(count == 0 ? 0D : totalEnergy / count)
                .build();
            results.add(result);
        }
        return results;
    }

    private Map<String, Object> emptyOverview() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalEvents", 0L);
        stats.put("totalEnergy", 0D);
        stats.put("avgDuration", 0D);
        stats.put("avgPower", 0D);
        stats.put("avgEnergy", 0D);
        stats.put("provinceCount", 0L);
        stats.put("cityCount", 0L);
        stats.put("stationCount", 0L);
        stats.put("vehicleCount", 0L);
        return stats;
    }

    private String safeLiteral(String value) {
        return value == null ? "" : value.replace("'", "''");
    }

    private String valueAsString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private double getDouble(Row row, String fieldName) {
        Object value = row.getAs(fieldName);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return value == null ? 0D : Double.parseDouble(String.valueOf(value));
    }

    private int getInt(Row row, String fieldName) {
        Object value = row.getAs(fieldName);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }

    private long getLong(Row row, String fieldName) {
        Object value = row.getAs(fieldName);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }

    private Boolean getBoolean(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value == null ? null : Boolean.parseBoolean(String.valueOf(value));
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate().atStartOfDay();
        }
        return null;
    }

    @PreDestroy
    public void destroy() {
        if (spark != null) {
            spark.stop();
            log.info("SparkSession stopped");
        }
    }
}
