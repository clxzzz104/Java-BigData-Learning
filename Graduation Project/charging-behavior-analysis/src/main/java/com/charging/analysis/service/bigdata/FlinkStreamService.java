package com.charging.analysis.service.bigdata;

import com.alibaba.fastjson.JSON;
import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.config.FlinkConfig;
import com.charging.analysis.config.KafkaConfig;
import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.connectors.kafka.FlinkKafkaConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Properties;

@Slf4j
@Service
public class FlinkStreamService {

    @Autowired
    private FlinkConfig flinkConfig;

    @Autowired
    private KafkaConfig kafkaConfig;

    @Autowired
    private ClusterConfig clusterConfig;

    private StreamExecutionEnvironment env;
    private boolean running = false;

    public void startStreamingJob() {
        if (!clusterConfig.isBigDataMode()) {
            log.info("Running in simulation mode, Flink streaming service disabled");
            return;
        }

        if (running) {
            log.warn("Flink streaming job is already running");
            return;
        }

        try {
            env = StreamExecutionEnvironment.getExecutionEnvironment();
            env.setParallelism(flinkConfig.getParallelism());
            env.enableCheckpointing(flinkConfig.getCheckpointInterval());

            Properties kafkaProps = new Properties();
            kafkaProps.setProperty("bootstrap.servers", kafkaConfig.getBootstrapServers());
            kafkaProps.setProperty("group.id", kafkaConfig.getGroupId());
            kafkaProps.setProperty("auto.offset.reset", kafkaConfig.getAutoOffsetReset());

            FlinkKafkaConsumer<String> kafkaConsumer = new FlinkKafkaConsumer<>(
                kafkaConfig.getTopic(),
                new SimpleStringSchema(),
                kafkaProps
            );

            DataStream<String> stream = env.addSource(kafkaConsumer);

            DataStream<ChargingEvent> events = stream
                .map(json -> JSON.parseObject(json, ChargingEvent.class))
                .filter(event -> event != null && event.getEventId() != null);

            events.addSink(new HudiSinkFunction());

            String jobName = "ChargingEventStreamingJob";
            env.executeAsync(jobName);
            running = true;

            log.info("Flink streaming job started: {}", jobName);
        } catch (Exception e) {
            log.error("Error starting Flink streaming job: {}", e.getMessage(), e);
        }
    }

    public void stopStreamingJob() {
        if (env != null) {
            running = false;
            log.info("Flink streaming job stopped");
        }
    }

    public boolean isRunning() {
        return running;
    }

    public String getJobStatus() {
        if (!clusterConfig.isBigDataMode()) {
            return "simulation";
        }
        return running ? "running" : "stopped";
    }
}