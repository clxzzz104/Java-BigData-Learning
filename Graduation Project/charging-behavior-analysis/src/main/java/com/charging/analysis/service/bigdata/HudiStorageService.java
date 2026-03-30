package com.charging.analysis.service.bigdata;

import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.config.HudiConfig;
import com.charging.analysis.config.SparkConfig;
import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class HudiStorageService {

    @Autowired
    private HudiConfig hudiConfig;

    @Autowired
    private SparkConfig sparkConfig;

    @Autowired
    private ClusterConfig clusterConfig;

    private SparkSession spark;

    @PostConstruct
    public void init() {
        if (!clusterConfig.isBigDataMode()) {
            log.info("Running in simulation mode, Hudi storage service disabled");
            return;
        }

        try {
            spark = SparkSession.builder()
                .appName(sparkConfig.getAppName())
                .master(sparkConfig.getMaster())
                .config("spark.serializer", "org.apache.spark.serializer.KryoSerializer")
                .config("spark.sql.extensions", "org.apache.spark.sql.hudi.HoodieSparkSessionExtension")
                .config("spark.sql.catalog.spark_catalog", "org.apache.spark.sql.hudi.catalog.HoodieCatalog")
                .config("spark.sql.hive.convertMetastoreParquet", "false")
                .config("spark.driver.memory", sparkConfig.getDriverMemory())
                .config("spark.executor.memory", sparkConfig.getExecutorMemory())
                .config("spark.yarn.maxAppAttempts", sparkConfig.getYarnMaxAppAttempts())
                .enableHiveSupport()
                .getOrCreate();

            spark.sparkContext().setLogLevel("WARN");
            log.info("SparkSession initialized successfully for Hudi storage");
        } catch (Exception e) {
            log.error("Failed to initialize SparkSession: {}", e.getMessage(), e);
        }
    }

    public void upsertToODS(List<ChargingEvent> events) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            log.warn("Hudi storage not available, skipping upsert");
            return;
        }

        try {
            Dataset<Row> eventData = spark.createDataFrame(
                events.stream().map(this::convertToRow).collect(java.util.stream.Collectors.toList()),
                getSchema()
            );

            Map<String, String> hudiOptions = new HashMap<>();
            hudiOptions.put("hoodie.table.name", hudiConfig.getTableName());
            hudiOptions.put("hoodie.datasource.write.recordkey.field", hudiConfig.getRecordKey());
            hudiOptions.put("hoodie.datasource.write.partitionpath.field", hudiConfig.getPartitionPath());
            hudiOptions.put("hoodie.datasource.write.precombine.field", hudiConfig.getPrecombineKey());
            hudiOptions.put("hoodie.datasource.write.table.type", hudiConfig.getTableType());
            hudiOptions.put("hoodie.datasource.write.operation", hudiConfig.getOperation());
            hudiOptions.put("hoodie.upsert.shuffle.parallelism", String.valueOf(hudiConfig.getParallelism()));
            
            if (Boolean.TRUE.equals(hudiConfig.getHiveSyncEnabled())) {
                hudiOptions.put("hoodie.datasource.hive_sync.enable", "true");
                hudiOptions.put("hoodie.datasource.hive_sync.database", hudiConfig.getHiveDatabase());
                hudiOptions.put("hoodie.datasource.hive_sync.table", hudiConfig.getHiveTable());
                hudiOptions.put("hoodie.datasource.hive_sync.partition_fields", hudiConfig.getPartitionPath());
                hudiOptions.put("hoodie.datasource.hive_sync.partition_extractor_class", "org.apache.hudi.hive.MultiPartKeysValueExtractor");
            }

            String tablePath = hudiConfig.getTableBasePath() + "/" + hudiConfig.getTableName();

            eventData.write()
                .format("hudi")
                .options(hudiOptions)
                .mode("append")
                .save(tablePath);

            log.info("Successfully upserted {} events to Hudi ODS table", events.size());
        } catch (Exception e) {
            log.error("Error upserting events to Hudi: {}", e.getMessage(), e);
        }
    }

    public Dataset<Row> queryFromODS(String dt, String province) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            log.warn("Hudi storage not available");
            return null;
        }

        try {
            String tablePath = hudiConfig.getTableBasePath() + "/" + hudiConfig.getTableName();
            
            Dataset<Row> data = spark.read()
                .format("hudi")
                .load(tablePath + "/*/*");

            if (dt != null && !dt.isEmpty()) {
                data = data.filter(data.col("dt").equalTo(dt));
            }
            if (province != null && !province.isEmpty()) {
                data = data.filter(data.col("province").equalTo(province));
            }

            return data;
        } catch (Exception e) {
            log.error("Error querying from Hudi: {}", e.getMessage(), e);
            return null;
        }
    }

    public Dataset<Row> incrementalQuery(String beginInstantTime, String endInstantTime) {
        if (!clusterConfig.isBigDataMode() || spark == null) {
            log.warn("Hudi storage not available");
            return null;
        }

        try {
            String tablePath = hudiConfig.getTableBasePath() + "/" + hudiConfig.getTableName();

            Map<String, String> options = new HashMap<>();
            options.put("hoodie.datasource.query.type", "incremental");
            options.put("hoodie.datasource.read.begin.instanttime", beginInstantTime);
            if (endInstantTime != null && !endInstantTime.isEmpty()) {
                options.put("hoodie.datasource.read.end.instanttime", endInstantTime);
            }

            Dataset<Row> incrementalData = spark.read()
                .format("hudi")
                .options(options)
                .load(tablePath);

            log.info("Incremental query completed from {} to {}", beginInstantTime, endInstantTime);
            return incrementalData;
        } catch (Exception e) {
            log.error("Error in incremental query: {}", e.getMessage(), e);
            return null;
        }
    }

    private org.apache.spark.sql.Row convertToRow(ChargingEvent event) {
        return org.apache.spark.sql.RowFactory.create(
            event.getEventId(),
            event.getStationId(),
            event.getVehicleId(),
            event.getStartTime() != null ? java.sql.Timestamp.valueOf(event.getStartTime()) : null,
            event.getEndTime() != null ? java.sql.Timestamp.valueOf(event.getEndTime()) : null,
            event.getChargingEnergy(),
            event.getChargingDuration(),
            event.getAvgPower(),
            event.getMaxPower(),
            event.getMinPower(),
            event.getStartSoc(),
            event.getEndSoc(),
            event.getElectricityPrice(),
            event.getProvince(),
            event.getCity(),
            event.getDistrict(),
            event.getVehicleType(),
            event.getVehicleBrand(),
            event.getUserType(),
            event.getTemperature(),
            event.getLatitude(),
            event.getLongitude(),
            event.getUpdateTime() != null ? java.sql.Timestamp.valueOf(event.getUpdateTime()) : null,
            event.getTimeSlot(),
            event.getIsHoliday(),
            event.getSeason(),
            event.getDt()
        );
    }

    private org.apache.spark.sql.types.StructType getSchema() {
        return new org.apache.spark.sql.types.StructType(new org.apache.spark.sql.types.StructField[]{
            org.apache.spark.sql.types.DataTypes.createStructField("event_id", org.apache.spark.sql.types.DataTypes.StringType, false),
            org.apache.spark.sql.types.DataTypes.createStructField("station_id", org.apache.spark.sql.types.DataTypes.StringType, false),
            org.apache.spark.sql.types.DataTypes.createStructField("vehicle_id", org.apache.spark.sql.types.DataTypes.StringType, false),
            org.apache.spark.sql.types.DataTypes.createStructField("start_time", org.apache.spark.sql.types.DataTypes.TimestampType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("end_time", org.apache.spark.sql.types.DataTypes.TimestampType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("charging_energy", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("charging_duration", org.apache.spark.sql.types.DataTypes.IntegerType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("avg_power", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("max_power", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("min_power", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("start_soc", org.apache.spark.sql.types.DataTypes.IntegerType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("end_soc", org.apache.spark.sql.types.DataTypes.IntegerType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("electricity_price", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("province", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("city", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("district", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("vehicle_type", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("vehicle_brand", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("user_type", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("temperature", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("latitude", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("longitude", org.apache.spark.sql.types.DataTypes.DoubleType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("update_time", org.apache.spark.sql.types.DataTypes.TimestampType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("time_slot", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("is_holiday", org.apache.spark.sql.types.DataTypes.BooleanType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("season", org.apache.spark.sql.types.DataTypes.StringType, true),
            org.apache.spark.sql.types.DataTypes.createStructField("dt", org.apache.spark.sql.types.DataTypes.StringType, true)
        });
    }

    @PreDestroy
    public void destroy() {
        if (spark != null) {
            spark.stop();
            log.info("SparkSession stopped");
        }
    }
}