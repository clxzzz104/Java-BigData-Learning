package com.charging.analysis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "kafka")
public class KafkaConfig {
    private String bootstrapServers;
    private String topic;
    private String groupId;
    private String autoOffsetReset;
    private Boolean enableAutoCommit;
    private String keyDeserializer;
    private String valueDeserializer;
    private String keySerializer;
    private String valueSerializer;
    private String acks;
    private Integer retries;
    private Integer batchSize;
    private Long bufferMemory;
}