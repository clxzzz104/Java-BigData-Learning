-- Charging behavior analysis warehouse bootstrap
-- Execute in Hive or Spark SQL after HDFS directories are created.
-- The Hudi ODS table `charging_ods` is expected to be created by the external
-- Kafka/Flink/Hudi ingestion job with Hive sync enabled.

CREATE DATABASE IF NOT EXISTS charging_analysis;
USE charging_analysis;

CREATE EXTERNAL TABLE IF NOT EXISTS dwd_charging_event (
    event_id STRING,
    station_id STRING,
    vehicle_id STRING,
    start_time TIMESTAMP,
    end_time TIMESTAMP,
    charging_energy DOUBLE,
    charging_duration INT,
    avg_power DOUBLE,
    max_power DOUBLE,
    min_power DOUBLE,
    start_soc INT,
    end_soc INT,
    electricity_price DOUBLE,
    province STRING,
    city STRING,
    district STRING,
    vehicle_type STRING,
    vehicle_brand STRING,
    user_type STRING,
    temperature DOUBLE,
    latitude DOUBLE,
    longitude DOUBLE,
    update_time TIMESTAMP,
    time_slot STRING,
    is_holiday BOOLEAN,
    season STRING
)
PARTITIONED BY (dt STRING)
STORED AS PARQUET
LOCATION '/warehouse/charging_analysis/dwd/dwd_charging_event';

CREATE EXTERNAL TABLE IF NOT EXISTS dws_charging_time (
    time_slot STRING,
    total_energy DOUBLE,
    total_duration BIGINT,
    avg_power DOUBLE,
    charging_count BIGINT,
    avg_energy DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS PARQUET
LOCATION '/warehouse/charging_analysis/dws/dws_charging_time';

CREATE EXTERNAL TABLE IF NOT EXISTS dws_charging_location (
    province STRING,
    city STRING,
    district STRING,
    total_energy DOUBLE,
    charging_count BIGINT,
    avg_energy DOUBLE,
    avg_duration DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS PARQUET
LOCATION '/warehouse/charging_analysis/dws/dws_charging_location';

CREATE EXTERNAL TABLE IF NOT EXISTS dws_charging_user (
    user_type STRING,
    vehicle_type STRING,
    total_energy DOUBLE,
    charging_count BIGINT,
    avg_duration DOUBLE,
    avg_power DOUBLE
)
PARTITIONED BY (dt STRING)
STORED AS PARQUET
LOCATION '/warehouse/charging_analysis/dws/dws_charging_user';

CREATE EXTERNAL TABLE IF NOT EXISTS ads_charging_prediction (
    prediction_date STRING,
    province STRING,
    city STRING,
    predicted_energy DOUBLE,
    confidence DOUBLE,
    model_type STRING,
    prediction_time TIMESTAMP
)
PARTITIONED BY (dt STRING)
STORED AS PARQUET
LOCATION '/warehouse/charging_analysis/ads/ads_charging_prediction';

-- Optional refresh commands after external jobs publish new partitions.
MSCK REPAIR TABLE dwd_charging_event;
MSCK REPAIR TABLE dws_charging_time;
MSCK REPAIR TABLE dws_charging_location;
MSCK REPAIR TABLE dws_charging_user;
MSCK REPAIR TABLE ads_charging_prediction;
