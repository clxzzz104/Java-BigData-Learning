# Spark Performance Optimization Best Practices

## Core Optimization Techniques

### 1. Data Partitioning

```java
// Repartition for better parallelism
Dataset<Row> df = spark.read().parquet("input.parquet")
    .repartition(200); // Adjust based on cluster size

// Coalesce to reduce partitions (no shuffle)
Dataset<Row> reduced = df.coalesce(10);
```

**Best Practices:**
- Target 128MB-256MB per partition
- Use `repartition()` when increasing partitions (causes shuffle)
- Use `coalesce()` when decreasing partitions (no shuffle)
- Consider data skew when choosing partition count

### 2. Caching Strategies

```java
// Cache frequently used DataFrames
Dataset<Row> cachedDF = spark.read().parquet("data.parquet")
    .filter(col("status").equalTo("active"))
    .cache();

// Use appropriate storage level
cachedDF.persist(StorageLevel.MEMORY_AND_DISK_SER());
```

**Storage Levels:**
- `MEMORY_ONLY`: Fastest but may not fit in memory
- `MEMORY_AND_DISK`: Spill to disk if needed
- `MEMORY_AND_DISK_SER`: Serialized for memory efficiency
- `DISK_ONLY`: Only store on disk

### 3. Broadcast Joins

```java
// Broadcast small tables for efficient joins
Dataset<Row> largeDF = spark.read().parquet("large_data.parquet");
Dataset<Row> smallDF = spark.read().parquet("small_lookup.parquet");

Dataset<Row> result = largeDF.join(
    broadcast(smallDF),
    largeDF.col("id").equalTo(smallDF.col("id"))
);
```

**When to use:**
- One side of join fits in memory (< 2GB)
- Small table is reused multiple times
- Avoids expensive shuffle operations

### 4. Predicate Pushdown

```java
// Push filters to data source
Dataset<Row> df = spark.read()
    .parquet("data.parquet")
    .filter(col("date").between("2024-01-01", "2024-01-31"))
    .filter(col("status").equalTo("active"));
```

**Benefits:**
- Reduces data read from disk
- Leverages Parquet/ORC column pruning
- Minimizes network transfer

### 5. Column Pruning

```java
// Select only needed columns
Dataset<Row> df = spark.read().parquet("data.parquet")
    .select("id", "name", "value");
```

**Benefits:**
- Reduces memory usage
- Faster serialization/deserialization
- Less network I/O

## Advanced Optimization

### 6. Adaptive Query Execution (AQE)

```java
SparkSession spark = SparkSession.builder()
    .appName("OptimizedJob")
    .config("spark.sql.adaptive.enabled", "true")
    .config("spark.sql.adaptive.coalescePartitions.enabled", "true")
    .config("spark.sql.adaptive.skewJoin.enabled", "true")
    .getOrCreate();
```

**Features:**
- Dynamically coalesces shuffle partitions
- Handles data skew automatically
- Optimizes join strategies

### 7. Efficient Aggregations

```java
// Use approximations for large datasets
Dataset<Row> approxCount = df.agg(
    approx_count_distinct(col("user_id")).alias("unique_users")
);

// Use proper aggregation functions
Dataset<Row> stats = df.groupBy("category")
    .agg(
        count("*").alias("count"),
        sum("value").alias("total"),
        avg("value").alias("average"),
        stddev("value").alias("stddev")
    );
```

### 8. Window Functions

```java
// Efficient window operations
WindowSpec window = Window
    .partitionBy("user_id")
    .orderBy("timestamp")
    .rowsBetween(Window.unboundedPreceding(), Window.currentRow());

Dataset<Row> result = df.withColumn(
    "running_sum",
    sum("value").over(window)
);
```

## Memory Management

### 9. Memory Configuration

```properties
# spark-defaults.conf
spark.executor.memory           8g
spark.executor.memoryOverhead   1g
spark.driver.memory             4g
spark.memory.fraction           0.6
spark.memory.storageFraction    0.5
```

### 10. Garbage Collection Tuning

```properties
spark.executor.extraJavaOptions  -XX:+UseG1GC -XX:MaxGCPauseMillis=200
spark.driver.extraJavaOptions   -XX:+UseG1GC -XX:MaxGCPauseMillis=200
```

## Monitoring and Debugging

### 11. Spark UI Metrics

Key metrics to monitor:
- **Task Duration**: Identify slow tasks
- **Shuffle Read/Write**: Check for data skew
- **GC Time**: High GC indicates memory pressure
- **Spill to Disk**: Memory insufficient

### 12. Query Plan Analysis

```java
// Examine execution plan
df.explain(true); // Extended plan

// Check for common issues:
// - Cartesian products
// - Unnecessary shuffles
// - Suboptimal join strategies
```

## Common Pitfalls to Avoid

1. **Collecting large datasets to driver**: Use `collect()` sparingly
2. **Creating too many small files**: Coalesce before writing
3. **Using UDFs unnecessarily**: Prefer built-in functions
4. **Ignoring data skew**: Repartition or use salting
5. **Not caching intermediate results**: Cache reused DataFrames
6. **Using default configurations**: Tune for your workload

## Performance Testing

```java
// Measure execution time
long startTime = System.currentTimeMillis();

// Your Spark job
Dataset<Row> result = df.transform(...);

long endTime = System.currentTimeMillis();
System.out.println("Execution time: " + (endTime - startTime) + "ms");
```

## Summary Checklist

- [ ] Appropriate partitioning strategy
- [ ] Caching frequently used data
- [ ] Broadcasting small tables
- [ ] Predicate pushdown enabled
- [ ] Column pruning applied
- [ ] AQE configured
- [ ] Memory settings optimized
- [ ] GC tuning applied
- [ ] Monitoring in place
- [ ] Performance tested
