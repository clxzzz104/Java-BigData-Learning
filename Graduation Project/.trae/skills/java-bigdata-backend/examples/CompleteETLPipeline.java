package com.example.bigdata;

import org.apache.spark.sql.Dataset;
import org.apache.spark.sql.Row;
import org.apache.spark.sql.SparkSession;
import org.apache.spark.sql.functions;
import static org.apache.spark.sql.functions.*;

/**
 * Complete ETL Pipeline Example
 * Demonstrates best practices for batch data processing with Spark
 */
public class CompleteETLPipeline {
    
    public static void main(String[] args) {
        SparkSession spark = SparkSession.builder()
            .appName("CompleteETLPipeline")
            .config("spark.sql.adaptive.enabled", "true")
            .config("spark.sql.adaptive.coalescePartitions.enabled", "true")
            .config("spark.sql.adaptive.skewJoin.enabled", "true")
            .getOrCreate();
        
        try {
            runETLPipeline(spark);
        } finally {
            spark.stop();
        }
    }
    
    public static void runETLPipeline(SparkSession spark) {
        // Step 1: Read raw data
        Dataset<Row> rawData = readRawData(spark);
        
        // Step 2: Data validation and cleaning
        Dataset<Row> cleanedData = cleanData(rawData);
        
        // Step 3: Data enrichment
        Dataset<Row> enrichedData = enrichData(spark, cleanedData);
        
        // Step 4: Aggregation
        Dataset<Row> aggregatedData = aggregateData(enrichedData);
        
        // Step 5: Write results
        writeResults(aggregatedData);
    }
    
    private static Dataset<Row> readRawData(SparkSession spark) {
        return spark.read()
            .option("header", "true")
            .option("inferSchema", "true")
            .csv("s3://raw-data/events/*.csv")
            .filter(col("event_date").between("2024-01-01", "2024-01-31"));
    }
    
    private static Dataset<Row> cleanData(Dataset<Row> rawData) {
        return rawData
            // Remove duplicates
            .dropDuplicates()
            // Handle null values
            .na().drop(new String[]{"user_id", "event_type"})
            // Validate data types
            .filter(col("value").geq(0))
            // Add metadata
            .withColumn("processed_at", current_timestamp())
            .withColumn("processing_date", to_date(col("processed_at")))
            // Optimize partitioning
            .repartition(col("processing_date"));
    }
    
    private static Dataset<Row> enrichData(SparkSession spark, Dataset<Row> cleanedData) {
        // Load reference data (small table - broadcast)
        Dataset<Row> userProfiles = spark.read()
            .parquet("s3://reference-data/user-profiles/")
            .cache();
        
        // Join with user profiles
        Dataset<Row> enriched = cleanedData.join(
            broadcast(userProfiles),
            cleanedData.col("user_id").equalTo(userProfiles.col("id")),
            "left"
        );
        
        // Add derived columns
        return enriched
            .withColumn("user_segment", 
                when(col("total_spent").gt(1000), "high_value")
                .when(col("total_spent").gt(500), "medium_value")
                .otherwise("low_value"))
            .withColumn("is_weekend", 
                dayofweek(col("event_date")).isin(1, 7))
            .select(
                cleanedData.col("*"),
                userProfiles.col("segment").as("profile_segment"),
                col("user_segment"),
                col("is_weekend")
            );
    }
    
    private static Dataset<Row> aggregateData(Dataset<Row> enrichedData) {
        return enrichedData
            .groupBy(
                col("processing_date"),
                col("event_type"),
                col("user_segment"),
                col("is_weekend")
            )
            .agg(
                count("*").as("event_count"),
                sum("value").as("total_value"),
                avg("value").as("avg_value"),
                stddev("value").as("stddev_value"),
                approx_count_distinct("user_id").as("unique_users")
            )
            .orderBy(col("processing_date"), col("event_type"));
    }
    
    private static void writeResults(Dataset<Row> aggregatedData) {
        // Write to Parquet with partitioning
        aggregatedData.write()
            .mode("overwrite")
            .partitionBy("processing_date")
            .parquet("s3://processed-data/aggregated-events/");
        
        // Also write summary statistics
        Dataset<Row> summary = aggregatedData
            .groupBy("event_type")
            .agg(
                sum("event_count").as("total_events"),
                sum("unique_users").as("total_users"),
                avg("avg_value").as("overall_avg_value")
            );
        
        summary.write()
            .mode("overwrite")
            .csv("s3://processed-data/summary/");
    }
}
