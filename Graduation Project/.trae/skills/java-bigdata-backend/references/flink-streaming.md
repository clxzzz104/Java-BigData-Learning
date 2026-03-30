# Flink Real-time Processing Best Practices

## Stream Processing Fundamentals

### 1. Event Time vs Processing Time

```java
// Configure event time processing
StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();

// Set watermark strategy
WatermarkStrategy<Event> watermarkStrategy = WatermarkStrategy
    .<Event>forBoundedOutOfOrderness(Duration.ofSeconds(5))
    .withTimestampAssigner((event, timestamp) -> event.getTimestamp());

DataStream<Event> events = env
    .addSource(new KafkaSource<>("events"))
    .assignTimestampsAndWatermarks(watermarkStrategy);
```

**Key Concepts:**
- **Event Time**: When the event actually occurred
- **Processing Time**: When the event is processed by Flink
- **Watermarks**: Mechanism to handle late events
- **Allowed Lateness**: Grace period for late data

### 2. Window Operations

```java
// Tumbling Window (fixed-size, non-overlapping)
DataStream<AggregatedResult> tumblingResults = events
    .keyBy(Event::getUserId)
    .window(TumblingEventTimeWindows.of(Time.minutes(5)))
    .aggregate(new ResultAggregator());

// Sliding Window (overlapping)
DataStream<AggregatedResult> slidingResults = events
    .keyBy(Event::getUserId)
    .window(SlidingEventTimeWindows.of(Time.minutes(10), Time.minutes(2)))
    .aggregate(new ResultAggregator());

// Session Window (dynamic)
DataStream<AggregatedResult> sessionResults = events
    .keyBy(Event::getUserId)
    .window(EventTimeSessionWindows.withGap(Time.minutes(30)))
    .aggregate(new ResultAggregator());
```

**Window Types:**
- **Tumbling**: Fixed size, non-overlapping
- **Sliding**: Fixed size, overlapping
- **Session**: Dynamic size based on activity gap
- **Global**: Single window per key

### 3. State Management

```java
// Keyed State
public class CountingFunction extends KeyedProcessFunction<String, Event, Result> {
    private ValueState<Long> countState;
    
    @Override
    public void open(Configuration parameters) {
        ValueStateDescriptor<Long> descriptor = new ValueStateDescriptor<>(
            "count",
            Types.LONG
        );
        countState = getRuntimeContext().getState(descriptor);
    }
    
    @Override
    public void processElement(Event event, Context ctx, Collector<Result> out) {
        Long count = countState.value();
        if (count == null) {
            count = 0L;
        }
        countState.update(count + 1);
        out.collect(new Result(ctx.getCurrentKey(), count));
    }
}

// Operator State (non-keyed)
public class BufferingSink extends RichSinkFunction<Event> {
    private ListState<Event> bufferState;
    private List<Event> buffer = new ArrayList<>();
    
    @Override
    public void open(Configuration parameters) {
        ListStateDescriptor<Event> descriptor = new ListStateDescriptor<>(
            "buffer",
            Event.class
        );
        bufferState = getRuntimeContext().getListState(descriptor);
    }
    
    @Override
    public void invoke(Event event, Context context) {
        buffer.add(event);
        if (buffer.size() >= 1000) {
            flush();
        }
    }
    
    private void flush() {
        // Process buffered events
        buffer.clear();
    }
}
```

**State Types:**
- **ValueState**: Single value per key
- **ListState**: List of values per key
- **MapState**: Map of key-value pairs
- **ReducingState**: Aggregated value per key
- **AggregatingState**: Custom aggregation per key

### 4. Checkpointing and Savepoints

```java
// Configure checkpointing
env.enableCheckpointing(60000); // Checkpoint every 60 seconds

CheckpointConfig checkpointConfig = env.getCheckpointConfig();
checkpointConfig.setCheckpointingMode(CheckpointingMode.EXACTLY_ONCE);
checkpointConfig.setMinPauseBetweenCheckpoints(30000);
checkpointConfig.setCheckpointTimeout(600000);
checkpointConfig.setMaxConcurrentCheckpoints(1);
checkpointConfig.enableExternalizedCheckpoints(
    CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION
);

// Configure state backend
env.setStateBackend(new RocksDBStateBackend("file:///checkpoints", true));
```

**Checkpointing Strategies:**
- **Exactly Once**: State consistency guaranteed
- **At Least Once**: May have duplicates
- **State Backends**: Memory, FsBackend, RocksDB

### 5. Handling Late Events

```java
// Define allowed lateness
DataStream<AggregatedResult> results = events
    .keyBy(Event::getUserId)
    .window(TumblingEventTimeWindows.of(Time.minutes(5)))
    .allowedLateness(Time.minutes(1))
    .sideOutputLateData(lateEventsTag)
    .aggregate(new ResultAggregator());

// Process late events separately
DataStream<Event> lateEvents = results
    .getSideOutput(lateEventsTag);
```

**Late Event Handling:**
- **Allowed Lateness**: Accept late events within window
- **Side Outputs**: Route late events to separate stream
- **Drop**: Discard late events

### 6. Join Operations

```java
// Interval Join (time-based)
DataStream<EnrichedEvent> enriched = orders
    .keyBy(Order::getOrderId)
    .intervalJoin(shipments.keyBy(Shipment::getOrderId))
    .between(Time.minutes(-5), Time.minutes(5))
    .process(new OrderEnrichmentProcessFunction());

// Regular Join (window-based)
DataStream<JoinedData> joined = stream1
    .join(stream2)
    .where(KeySelector1)
    .equalTo(KeySelector2)
    .window(TumblingEventTimeWindows.of(Time.hours(1)))
    .apply(new JoinFunction<>());
```

**Join Types:**
- **Interval Join**: Time-bounded join
- **Window Join**: Join within window
- **CoGroup**: More flexible grouping

## Performance Optimization

### 7. Parallelism Configuration

```java
// Set operator-level parallelism
DataStream<Event> stream = env
    .addSource(new KafkaSource<>("events"))
    .setParallelism(4)
    .keyBy(Event::getUserId)
    .window(TumblingEventTimeWindows.of(Time.minutes(5)))
    .aggregate(new Aggregator())
    .setParallelism(8);
```

**Parallelism Guidelines:**
- Source parallelism = Kafka partitions
- Window parallelism = number of keys
- Sink parallelism = downstream capacity

### 8. Backpressure Handling

```java
// Configure backpressure
env.getConfig().setExecutionRetryStrategy(
    ExecutionRetryStrategy.builder()
        .maxAttempts(3)
        .delayBetweenAttempts(Duration.ofSeconds(5))
        .build()
);

// Monitor backpressure
// Use Flink Web UI to identify bottlenecks
```

### 9. Serialization Optimization

```java
// Use efficient serializers
env.getConfig().registerTypeWithKryoSerializer(
    Event.class,
    EventSerializer.class
);

// Use POJOs for better serialization
public class Event {
    public String userId;
    public long timestamp;
    public double value;
    // Getters and setters
}
```

## Monitoring and Debugging

### 10. Metrics Collection

```java
// Custom metrics
public class MetricsAggregator extends AggregateFunction<Event, Result, Result> {
    private transient Counter eventCounter;
    
    @Override
    public void open(Configuration parameters) {
        eventCounter = getRuntimeContext()
            .getMetricGroup()
            .counter("events_processed");
    }
    
    @Override
    public Result add(Event event, Result accumulator) {
        eventCounter.inc();
        // Process event
        return accumulator;
    }
}
```

**Key Metrics:**
- Records processed per second
- Latency (event time vs processing time)
- Checkpoint duration
- Backpressure ratio

### 11. Flink Web UI

Monitor:
- Job status and progress
- Operator metrics
- Checkpoint statistics
- Task manager resources
- Backpressure indicators

## Common Patterns

### 12. Pattern Detection (CEP)

```java
// Define pattern
Pattern<Event, ?> pattern = Pattern.<Event>begin("start")
    .where(event -> event.getType().equals("start"))
    .next("middle")
    .where(event -> event.getType().equals("middle"))
    .within(Time.minutes(10));

// Apply pattern
PatternStream<Event> patternStream = CEP.pattern(events, pattern);

DataStream<Alert> alerts = patternStream.select(pattern -> {
    Event start = pattern.get("start").get(0);
    Event middle = pattern.get("middle").get(0);
    return new Alert(start, middle);
});
```

### 13. Dynamic Scaling

```java
// Savepoint for scaling
String savepointPath = "file:///savepoints";
JobID jobId = ...;

// Trigger savepoint
String savepoint = client.triggerSavepoint(jobId, savepointPath).get();

// Stop job, change parallelism, restore from savepoint
client.restoreJob(jobId, savepoint);
```

## Best Practices Summary

1. **Always use event time** for accurate processing
2. **Configure appropriate watermarks** based on data characteristics
3. **Choose correct window type** for your use case
4. **Implement proper checkpointing** for fault tolerance
5. **Handle late events** appropriately
6. **Monitor metrics** continuously
7. **Optimize serialization** for better performance
8. **Use state wisely** - avoid large state
9. **Test with realistic data** before production
10. **Plan for scaling** from the beginning

## Troubleshooting

### Common Issues

**Checkpoint Failures**
- Increase checkpoint timeout
- Optimize state size
- Check network connectivity

**High Latency**
- Reduce checkpoint interval
- Optimize operator chain
- Check backpressure

**State Too Large**
- Use state TTL
- Implement state cleanup
- Consider RocksDB backend

**Out of Order Events**
- Adjust watermark strategy
- Increase allowed lateness
- Use side outputs for late events
