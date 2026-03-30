# 新能源汽车充电行为时序数据分析系统

基于 Hudi+Hive 的新能源汽车充电行为时序数据分析系统，旨在解决新能源汽车充电数据存储更新效率低、历史数据分析滞后性高、复杂充电行为模式挖掘困难等问题。

## 系统架构

### 技术栈
- **开发语言**: Java 8+, Python 3.8+
- **数据存储**: HDFS, Hudi (MOR表类型), Hive
- **数据处理**: Spark, Flink
- **消息队列**: Kafka
- **机器学习**: Spark MLlib, PySpark
- **可视化**: Superset, ECharts
- **权限管理**: RBAC模型

### 系统模块

1. **数据采集与接入模块**
   - Kafka实时数据采集
   - 支持CSV/JSON格式批量导入
   - 数据传输SSL加密

2. **数据存储与增量管理模块**
   - HDFS分布式存储
   - Hudi MOR表支持高频更新
   - Hive三层模型（ODS/DWD/DWS）

3. **时序数据处理与清洗模块**
   - 滑动窗口去重
   - Z-Score离群值检测
   - 时间戳对齐
   - 功率异常检测

4. **充电行为多维度分析模块**
   - 时间维度分析（峰谷平、节假日、季节）
   - 空间维度分析（省-市-充电站）
   - 对象维度分析（用户类型、车辆类型）

5. **深度模式挖掘模块**
   - FP-Growth关联规则挖掘
   - K-Means用户聚类分析
   - 充电高峰时段因素分析

6. **未来充电量预测模块**
   - ARIMA区域级预测
   - LSTM站点级预测
   - 预测精度评估

7. **数据可视化模块**
   - 热力图展示充电热点
   - 时序趋势图展示负荷波动
   - 多维度统计报表

8. **用户与权限管理模块**
   - RBAC权限模型
   - 用户注册登录
   - 操作审计日志

## 开发指南

### 环境要求

- Java 8+
- Maven 3.6+
- Hadoop 3.3.4 (3节点集群)
- Hive 3.1.3
- Spark 3.3.2
- Flink 1.14.6 (兼容Java 8)
- Kafka 3.4.0
- Python 3.8+ (用于PySpark)

### 项目结构

```
charging-behavior-analysis/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/charging/analysis/
│   │   │       ├── model/          # 数据模型
│   │   │       ├── service/        # 业务服务
│   │   │       ├── streaming/      # 流处理
│   │   │       └── batch/          # 批处理
│   │   └── resources/
│   │       └── application.yml     # 配置文件
│   └── test/
│       └── java/
│           └── com/charging/analysis/
│               └── service/        # 测试用例
├── logs/                           # 日志目录
├── deploy.sh                       # 部署脚本
├── stop.sh                         # 停止脚本
└── pom.xml                         # Maven配置
```

### 开发流程

1. **克隆项目**
```bash
cd "d:\Java-BigData-Learning\Graduation Project\charging-behavior-analysis"
```

2. **配置环境**
编辑 `src/main/resources/application.yml`，配置Kafka、Hudi、Hive等连接信息：

```yaml
# Kafka配置
kafka:
  bootstrap-servers: localhost:9092
  topic: charging-events
  group-id: charging-consumer-group

# Hudi配置
hudi:
  table-base-path: hdfs://localhost:9000/hudi
  table-name: charging_ods
  record-key: event_id
  partition-path: dt,province
  precombine-key: update_time

# Hive配置
hive:
  metastore-uri: thrift://localhost:9083
  database: charging_analysis

# Spark配置
spark:
  master: yarn
  deploy-mode: cluster
  executor-memory: 4g
  driver-memory: 2g
  num-executors: 4
  executor-cores: 2

# Flink配置
flink:
  jobmanager-memory: 2g
  taskmanager-memory: 4g
  taskmanager-slots: 2
```

3. **编译项目**
```bash
mvn clean package -DskipTests
```

4. **运行测试**
```bash
mvn test
```

## 部署说明

### 系统部署

1. **准备环境**
   - 确保Hadoop集群已启动（HDFS, YARN）
   - 确保Kafka服务已启动
   - 确保Hive服务已启动
   - 确保Spark和Flink环境已配置

2. **执行部署脚本**
```bash
chmod +x deploy.sh
./deploy.sh
```

部署脚本会执行以下操作：
- 上传JAR包到HDFS
- 创建Hudi表
- 启动Flink流处理任务
- 启动Web应用

3. **访问应用**
- 应用地址: http://localhost:8080
- 默认账号: admin / admin

### 停止系统

```bash
chmod +x stop.sh
./stop.sh
```

## 数据采集

### 实时数据采集
系统通过Kafka实时采集充电数据，支持以下数据格式：

```json
{
  "event_id": "EV001",
  "station_id": "ST001",
  "vehicle_id": "VH001",
  "start_time": "2024-01-01 10:00:00",
  "end_time": "2024-01-01 12:00:00",
  "charging_energy": 30.5,
  "charging_duration": 120,
  "avg_power": 15.25,
  "max_power": 22.0,
  "min_power": 10.0,
  "start_soc": 20,
  "end_soc": 80,
  "electricity_price": 1.2,
  "province": "北京市",
  "city": "北京市",
  "district": "朝阳区",
  "vehicle_type": "乘用车",
  "vehicle_brand": "比亚迪",
  "user_type": "个人",
  "temperature": 25.0,
  "latitude": 39.9042,
  "longitude": 116.4074
}
```

### 批量数据导入
支持CSV/JSON格式的历史数据导入，文件格式如下：

**CSV格式**：
```csv
event_id,station_id,vehicle_id,start_time,end_time,charging_energy,charging_duration,avg_power,max_power,min_power,start_soc,end_soc,electricity_price,province,city,district,vehicle_type,vehicle_brand,user_type,temperature,latitude,longitude
EV001,ST001,VH001,2024-01-01 10:00:00,2024-01-01 12:00:00,30.5,120,15.25,22.0,10.0,20,80,1.2,北京市,北京市,朝阳区,乘用车,比亚迪,个人,25.0,39.9042,116.4074
```

## 核心功能实现

### Hudi数据存储

使用Hudi MOR表类型，支持高频更新和增量查询：

```java
public void upsertToODS(Dataset<Row> eventData) {
    Map<String, String> hudiOptions = new HashMap<>();
    hudiOptions.put("hoodie.table.name", "charging_ods");
    hudiOptions.put("hoodie.datasource.write.recordkey.field", "event_id");
    hudiOptions.put("hoodie.datasource.write.partitionpath.field", "dt,province");
    hudiOptions.put("hoodie.datasource.write.precombine.field", "update_time");
    hudiOptions.put("hoodie.upsert.shuffle.parallelism", "200");
    hudiOptions.put("hoodie.datasource.write.operation", "upsert");
    hudiOptions.put("hoodie.datasource.write.table.type", "MERGE_ON_READ");
    
    eventData.write()
        .format("hudi")
        .options(hudiOptions)
        .mode("append")
        .save("hdfs://localhost:9000/hudi/charging_ods");
}
```

### Flink实时流处理

使用Flink进行实时数据处理：

```java
DataStream<ChargingEvent> stream = env
    .addSource(new FlinkKafkaConsumer<>
        "charging-events",
        new ChargingEventDeserializer(),
        properties
    )
    .keyBy(ChargingEvent::getStationId)
    .window(TumblingProcessingTimeWindows.of(Time.minutes(1)))
    .aggregate(new ChargingStatisticsAggregator());
```

### Spark MLlib聚类分析

使用K-Means进行用户聚类：

```java
KMeans kmeans = new KMeans()
    .setK(3)
    .setSeed(1L)
    .setMaxIter(20);

KMeansModel model = kmeans.fit(assembledData);
Dataset<Row> predictions = model.transform(assembledData);
```

## 监控与维护

### 监控端点
系统提供以下监控端点：

- 健康检查: http://localhost:8080/actuator/health
- 应用信息: http://localhost:8080/actuator/info
- 指标数据: http://localhost:8080/actuator/metrics
- Prometheus: http://localhost:8080/actuator/prometheus

### 常见问题

1. **Hudi表创建失败**
   - 检查HDFS连接和权限配置
   - 确保Hudi依赖版本与Spark版本兼容

2. **Kafka连接失败**
   - 确认Kafka服务已启动
   - 检查bootstrap-servers配置
   - 验证网络连接

3. **Hive查询慢**
   - 优化分区策略，启用分区剪枝
   - 合理设置Bucket数
   - 启用向量执行

4. **Flink任务失败**
   - 检查checkpoint配置
   - 调整并行度
   - 查看Flink日志

5. **Spark作业执行慢**
   - 优化数据倾斜
   - 调整内存配置
   - 使用广播变量减少数据传输

## 技术支持

如有问题，请联系开发团队或查看项目文档。

## 许可证

本项目仅用于学习和研究目的。

## 致谢

感谢所有为本项目做出贡献的开发者。