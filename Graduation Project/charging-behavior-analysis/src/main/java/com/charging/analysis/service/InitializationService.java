package com.charging.analysis.service;

import com.charging.analysis.model.ChargingEvent;
import com.charging.analysis.config.ClusterConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class InitializationService {

    private final DataSimulationService dataSimulationService;
    private final DataAnalysisService dataAnalysisService;
    private final ClusterConfig clusterConfig;

    public InitializationService(DataSimulationService dataSimulationService,
                                 DataAnalysisService dataAnalysisService,
                                 ClusterConfig clusterConfig) {
        this.dataSimulationService = dataSimulationService;
        this.dataAnalysisService = dataAnalysisService;
        this.clusterConfig = clusterConfig;
    }

    @Value("${simulation.enabled:false}")
    private boolean simulationEnabled;

    @Value("${simulation.data-count:1000}")
    private int initialDataCount;

    @EventListener(ApplicationReadyEvent.class)
    public void initializeData() {
        if (!simulationEnabled || clusterConfig.isBigDataMode()) {
            log.info("Skipping local sample initialization because simulation mode is disabled");
            return;
        }

        log.info("Initializing system with sample data...");
        
        try {
            int count = Math.min(initialDataCount, 500);
            for (int i = 0; i < count; i++) {
                ChargingEvent event = dataSimulationService.generateRandomEvent();
                dataAnalysisService.addEvent(event);
                
                int generated = i + 1;
                if (generated % 100 == 0 || generated == count) {
                    log.info("Generated {} events", generated);
                }
            }
            
            log.info("System initialized with {} sample events", count);
            
            if (simulationEnabled) {
                log.info("Real-time simulation is enabled, data will be generated continuously");
            }
        } catch (Exception e) {
            log.error("Error initializing data: {}", e.getMessage(), e);
        }
    }
}
