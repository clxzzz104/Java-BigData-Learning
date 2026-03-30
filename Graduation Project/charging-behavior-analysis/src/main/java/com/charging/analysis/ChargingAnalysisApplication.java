package com.charging.analysis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@Slf4j
@SpringBootApplication
@EnableScheduling
public class ChargingAnalysisApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChargingAnalysisApplication.class, args);
        log.info("========================================");
        log.info("新能源汽车充电行为时序数据分析系统启动成功!");
        log.info("访问地址: http://localhost:8080");
        log.info("API文档: http://localhost:8080/api");
        log.info("========================================");
    }
}