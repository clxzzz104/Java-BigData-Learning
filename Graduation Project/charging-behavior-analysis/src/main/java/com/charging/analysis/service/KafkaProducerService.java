package com.charging.analysis.service;

import com.alibaba.fastjson.JSON;
import com.charging.analysis.config.KafkaConfig;
import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.Properties;
import java.util.concurrent.Future;

@Slf4j
@Service
public class KafkaProducerService {

    @Autowired
    private KafkaConfig kafkaConfig;

    private KafkaProducer<String, String> producer;

    @PostConstruct
    public void init() {
        try {
            Properties props = new Properties();
            props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafkaConfig.getBootstrapServers());
            props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, kafkaConfig.getKeySerializer());
            props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, kafkaConfig.getValueSerializer());
            props.put(ProducerConfig.ACKS_CONFIG, kafkaConfig.getAcks());
            props.put(ProducerConfig.RETRIES_CONFIG, kafkaConfig.getRetries());
            props.put(ProducerConfig.BATCH_SIZE_CONFIG, kafkaConfig.getBatchSize());
            props.put(ProducerConfig.BUFFER_MEMORY_CONFIG, kafkaConfig.getBufferMemory());
            
            producer = new KafkaProducer<>(props);
            log.info("Kafka Producer initialized successfully");
        } catch (Exception e) {
            log.warn("Kafka Producer initialization failed (running in simulation mode): {}", e.getMessage());
        }
    }

    public void sendChargingEvent(ChargingEvent event) {
        if (producer == null) {
            log.debug("Kafka producer not available, skipping event: {}", event.getEventId());
            return;
        }
        
        try {
            String json = JSON.toJSONString(event);
            ProducerRecord<String, String> record = new ProducerRecord<>(
                kafkaConfig.getTopic(),
                event.getEventId(),
                json
            );
            
            Future<RecordMetadata> future = producer.send(record, (metadata, exception) -> {
                if (exception != null) {
                    log.error("Failed to send message to Kafka: {}", exception.getMessage());
                } else {
                    log.debug("Message sent to partition {} with offset {}", 
                        metadata.partition(), metadata.offset());
                }
            });
            
            log.info("Sent charging event to Kafka: eventId={}", event.getEventId());
        } catch (Exception e) {
            log.error("Error sending charging event to Kafka: {}", e.getMessage(), e);
        }
    }

    public void sendChargingEventSync(ChargingEvent event) throws Exception {
        if (producer == null) {
            log.debug("Kafka producer not available, skipping event: {}", event.getEventId());
            return;
        }
        
        try {
            String json = JSON.toJSONString(event);
            ProducerRecord<String, String> record = new ProducerRecord<>(
                kafkaConfig.getTopic(),
                event.getEventId(),
                json
            );
            
            producer.send(record).get();
            log.info("Sent charging event to Kafka synchronously: eventId={}", event.getEventId());
        } catch (Exception e) {
            log.error("Error sending charging event to Kafka: {}", e.getMessage(), e);
            throw e;
        }
    }

    @PreDestroy
    public void destroy() {
        if (producer != null) {
            producer.flush();
            producer.close();
            log.info("Kafka Producer closed");
        }
    }
}