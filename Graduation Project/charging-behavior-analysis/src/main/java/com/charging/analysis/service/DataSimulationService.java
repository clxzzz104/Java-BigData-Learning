package com.charging.analysis.service;

import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class DataSimulationService {

    @Autowired
    private KafkaProducerService kafkaProducerService;

    @Value("${simulation.enabled:false}")
    private boolean simulationEnabled;

    @Value("${simulation.data-count:1000}")
    private int dataCount;

    @Value("${simulation.interval-ms:1000}")
    private int intervalMs;

    private final Random random = new Random();
    private final AtomicLong eventCounter = new AtomicLong(0);

    private final String[] provinces = {"北京市", "上海市", "广东省", "江苏省", "浙江省"};
    private final String[][] cities = {
        {"北京市"},
        {"上海市"},
        {"广州市", "深圳市", "东莞市"},
        {"南京市", "苏州市", "无锡市"},
        {"杭州市", "宁波市", "温州市"}
    };
    private final String[][][] districts = {
        {{"朝阳区", "海淀区", "西城区", "东城区", "丰台区"}},
        {{"浦东新区", "静安区", "徐汇区", "黄浦区", "长宁区"}},
        {{"天河区", "越秀区", "白云区"}, {"南山区", "福田区", "罗湖区"}, {"莞城区", "南城区", "东城区"}},
        {{"玄武区", "鼓楼区", "建邺区"}, {"姑苏区", "吴中区", "相城区"}, {"滨湖区", "梁溪区", "锡山区"}},
        {{"西湖区", "上城区", "拱墅区"}, {"海曙区", "江北区", "鄞州区"}, {"鹿城区", "龙湾区", "瓯海区"}}
    };
    private final String[] vehicleTypes = {"乘用车", "商用车"};
    private final String[] vehicleBrands = {"比亚迪", "特斯拉", "蔚来", "小鹏", "理想", "宝马", "奔驰", "奥迪"};
    private final String[] userTypes = {"个人", "企业"};

    public ChargingEvent generateRandomEvent() {
        int provinceIndex = random.nextInt(provinces.length);
        int cityIndex = random.nextInt(cities[provinceIndex].length);
        int districtIndex = random.nextInt(districts[provinceIndex][cityIndex].length);

        LocalDateTime now = LocalDateTime.now();
        int chargingDuration = 30 + random.nextInt(150);
        LocalDateTime startTime = now.minusMinutes(chargingDuration + random.nextInt(60));
        LocalDateTime endTime = startTime.plusMinutes(chargingDuration);

        double avgPower = 10 + random.nextDouble() * 20;
        double maxPower = avgPower + random.nextDouble() * 5;
        double minPower = avgPower - random.nextDouble() * 5;
        double chargingEnergy = avgPower * chargingDuration / 60.0;

        int startSoc = random.nextInt(50);
        int endSoc = startSoc + 20 + random.nextInt(50);
        if (endSoc > 100) endSoc = 100;

        ChargingEvent event = ChargingEvent.builder()
            .eventId("EV" + String.format("%06d", eventCounter.incrementAndGet()))
            .stationId("ST" + String.format("%03d", random.nextInt(100) + 1))
            .vehicleId("VH" + String.format("%05d", random.nextInt(10000) + 1))
            .startTime(startTime)
            .endTime(endTime)
            .chargingEnergy(Math.round(chargingEnergy * 100.0) / 100.0)
            .chargingDuration(chargingDuration)
            .avgPower(Math.round(avgPower * 100.0) / 100.0)
            .maxPower(Math.round(maxPower * 100.0) / 100.0)
            .minPower(Math.round(minPower * 100.0) / 100.0)
            .startSoc(startSoc)
            .endSoc(endSoc)
            .electricityPrice(0.8 + random.nextDouble() * 0.8)
            .province(provinces[provinceIndex])
            .city(cities[provinceIndex][cityIndex])
            .district(districts[provinceIndex][cityIndex][districtIndex])
            .vehicleType(vehicleTypes[random.nextInt(vehicleTypes.length)])
            .vehicleBrand(vehicleBrands[random.nextInt(vehicleBrands.length)])
            .userType(userTypes[random.nextInt(userTypes.length)])
            .temperature(-5 + random.nextDouble() * 40)
            .latitude(20 + random.nextDouble() * 25)
            .longitude(100 + random.nextDouble() * 30)
            .updateTime(LocalDateTime.now())
            .build();

        event.calculateDerivedFields();
        return event;
    }

    public void startSimulation() {
        if (!simulationEnabled) {
            log.info("Data simulation is disabled");
            return;
        }

        log.info("Starting data simulation with {} events", dataCount);
        for (int i = 0; i < dataCount; i++) {
            ChargingEvent event = generateRandomEvent();
            kafkaProducerService.sendChargingEvent(event);
            
            try {
                Thread.sleep(intervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        log.info("Data simulation completed");
    }

    @Scheduled(fixedRate = 5000)
    public void generateRealTimeData() {
        if (!simulationEnabled) {
            return;
        }
        
        ChargingEvent event = generateRandomEvent();
        kafkaProducerService.sendChargingEvent(event);
        log.debug("Generated real-time event: {}", event.getEventId());
    }

    public List<ChargingEvent> generateBatchData(int count) {
        log.info("Generating {} batch events", count);
        List<ChargingEvent> generatedEvents = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ChargingEvent event = generateRandomEvent();
            kafkaProducerService.sendChargingEvent(event);
            generatedEvents.add(event);
        }
        log.info("Batch data generation completed");
        return generatedEvents;
    }
}
