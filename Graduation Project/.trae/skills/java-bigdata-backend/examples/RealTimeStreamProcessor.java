package com.example.bigdata.flink;

import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.AggregateFunction;
import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.api.common.typeinfo.Types;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.streaming.api.functions.source.SourceFunction;
import org.apache.flink.streaming.api.windowing.assigners.TumblingEventTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.flink.util.Collector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Real-time Stream Processing Example
 * Demonstrates Flink streaming best practices with event time processing
 */
public class RealTimeStreamProcessor {
    
    public static void main(String[] args) throws Exception {
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        
        // Configure checkpointing
        env.enableCheckpointing(60000);
        env.getCheckpointConfig().setCheckpointingMode(
            org.apache.flink.streaming.api.CheckpointingMode.EXACTLY_ONCE
        );
        
        // Create event stream
        DataStream<Event> events = env
            .addSource(new EventSource())
            .assignTimestampsAndWatermarks(
                WatermarkStrategy.<Event>forBoundedOutOfOrderness(Duration.ofSeconds(5))
                    .withTimestampAssigner((event, timestamp) -> event.getTimestamp())
            );
        
        // Process events with windowing
        DataStream<AggregatedMetrics> metrics = events
            .keyBy(Event::getUserId)
            .window(TumblingEventTimeWindows.of(Time.minutes(5)))
            .aggregate(new MetricsAggregator());
        
        // Detect anomalies
        DataStream<Alert> alerts = events
            .keyBy(Event::getUserId)
            .process(new AnomalyDetector());
        
        // Output results
        metrics.print();
        alerts.print();
        
        env.execute("RealTimeStreamProcessor");
    }
    
    // Event data class
    public static class Event {
        private String userId;
        private String eventType;
        private double value;
        private long timestamp;
        
        public Event() {}
        
        public Event(String userId, String eventType, double value, long timestamp) {
            this.userId = userId;
            this.eventType = eventType;
            this.value = value;
            this.timestamp = timestamp;
        }
        
        // Getters and setters
        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }
        public String getEventType() { return eventType; }
        public void setEventType(String eventType) { this.eventType = eventType; }
        public double getValue() { return value; }
        public void setValue(double value) { this.value = value; }
        public long getTimestamp() { return timestamp; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    }
    
    // Aggregated metrics
    public static class AggregatedMetrics {
        private String userId;
        private long count;
        private double sum;
        private double avg;
        private double min;
        private double max;
        private long windowStart;
        private long windowEnd;
        
        public AggregatedMetrics() {}
        
        public AggregatedMetrics(String userId, long count, double sum, 
                                 double avg, double min, double max,
                                 long windowStart, long windowEnd) {
            this.userId = userId;
            this.count = count;
            this.sum = sum;
            this.avg = avg;
            this.min = min;
            this.max = max;
            this.windowStart = windowStart;
            this.windowEnd = windowEnd;
        }
        
        // Getters and setters
        public String getUserId() { return userId; }
        public long getCount() { return count; }
        public double getSum() { return sum; }
        public double getAvg() { return avg; }
        public double getMin() { return min; }
        public double getMax() { return max; }
        public long getWindowStart() { return windowStart; }
        public long getWindowEnd() { return windowEnd; }
    }
    
    // Alert for anomalies
    public static class Alert {
        private String userId;
        private String alertType;
        private double value;
        private long timestamp;
        private String message;
        
        public Alert(String userId, String alertType, double value, 
                    long timestamp, String message) {
            this.userId = userId;
            this.alertType = alertType;
            this.value = value;
            this.timestamp = timestamp;
            this.message = message;
        }
        
        // Getters
        public String getUserId() { return userId; }
        public String getAlertType() { return alertType; }
        public double getValue() { return value; }
        public long getTimestamp() { return timestamp; }
        public String getMessage() { return message; }
    }
    
    // Metrics accumulator
    public static class MetricsAccumulator {
        private long count;
        private double sum;
        private double min;
        private double max;
        private List<Double> values = new ArrayList<>();
        
        public MetricsAccumulator() {
            this.count = 0;
            this.sum = 0;
            this.min = Double.MAX_VALUE;
            this.max = Double.MIN_VALUE;
        }
        
        public void add(double value) {
            count++;
            sum += value;
            min = Math.min(min, value);
            max = Math.max(max, value);
            values.add(value);
        }
        
        public long getCount() { return count; }
        public double getSum() { return sum; }
        public double getMin() { return min; }
        public double getMax() { return max; }
        public List<Double> getValues() { return values; }
    }
    
    // Custom aggregate function
    public static class MetricsAggregator implements 
            AggregateFunction<Event, MetricsAccumulator, AggregatedMetrics> {
        
        @Override
        public MetricsAccumulator createAccumulator() {
            return new MetricsAccumulator();
        }
        
        @Override
        public MetricsAccumulator add(Event event, MetricsAccumulator accumulator) {
            accumulator.add(event.getValue());
            return accumulator;
        }
        
        @Override
        public AggregatedMetrics getResult(MetricsAccumulator accumulator) {
            return new AggregatedMetrics(
                "", // Will be set by key
                accumulator.getCount(),
                accumulator.getSum(),
                accumulator.getSum() / accumulator.getCount(),
                accumulator.getMin(),
                accumulator.getMax(),
                0, // Will be set by window
                0
            );
        }
        
        @Override
        public MetricsAccumulator merge(MetricsAccumulator a, MetricsAccumulator b) {
            MetricsAccumulator merged = new MetricsAccumulator();
            merged.count = a.count + b.count;
            merged.sum = a.sum + b.sum;
            merged.min = Math.min(a.min, b.min);
            merged.max = Math.max(a.max, b.max);
            merged.values.addAll(a.values);
            merged.values.addAll(b.values);
            return merged;
        }
    }
    
    // Anomaly detector using state
    public static class AnomalyDetector extends KeyedProcessFunction<String, Event, Alert> {
        private transient ValueState<Double> lastValue;
        private transient ValueState<Long> lastTimestamp;
        
        @Override
        public void open(Configuration parameters) {
            ValueStateDescriptor<Double> valueDescriptor = new ValueStateDescriptor<>(
                "lastValue",
                Types.DOUBLE
            );
            lastValue = getRuntimeContext().getState(valueDescriptor);
            
            ValueStateDescriptor<Long> timestampDescriptor = new ValueStateDescriptor<>(
                "lastTimestamp",
                Types.LONG
            );
            lastTimestamp = getRuntimeContext().getState(timestampDescriptor);
        }
        
        @Override
        public void processElement(Event event, Context ctx, Collector<Alert> out) throws Exception {
            Double lastVal = lastValue.value();
            Long lastTs = lastTimestamp.value();
            
            if (lastVal != null) {
                // Detect sudden spike (more than 10x increase)
                if (event.getValue() > lastVal * 10) {
                    out.collect(new Alert(
                        event.getUserId(),
                        "SPIKE_DETECTED",
                        event.getValue(),
                        event.getTimestamp(),
                        String.format("Value spike detected: %.2f -> %.2f", lastVal, event.getValue())
                    ));
                }
                
                // Detect sudden drop (more than 90% decrease)
                if (event.getValue() < lastVal * 0.1) {
                    out.collect(new Alert(
                        event.getUserId(),
                        "DROP_DETECTED",
                        event.getValue(),
                        event.getTimestamp(),
                        String.format("Value drop detected: %.2f -> %.2f", lastVal, event.getValue())
                    ));
                }
            }
            
            // Update state
            lastValue.update(event.getValue());
            lastTimestamp.update(event.getTimestamp());
        }
    }
    
    // Event source for testing
    public static class EventSource implements SourceFunction<Event> {
        private volatile boolean isRunning = true;
        private final Random random = new Random();
        private final String[] userIds = {"user1", "user2", "user3", "user4", "user5"};
        private final String[] eventTypes = {"click", "purchase", "view", "signup"};
        
        @Override
        public void run(SourceContext<Event> ctx) throws Exception {
            while (isRunning) {
                String userId = userIds[random.nextInt(userIds.length)];
                String eventType = eventTypes[random.nextInt(eventTypes.length)];
                double value = random.nextDouble() * 100;
                long timestamp = System.currentTimeMillis();
                
                ctx.collect(new Event(userId, eventType, value, timestamp));
                Thread.sleep(100); // 10 events per second
            }
        }
        
        @Override
        public void cancel() {
            isRunning = false;
        }
    }
}
