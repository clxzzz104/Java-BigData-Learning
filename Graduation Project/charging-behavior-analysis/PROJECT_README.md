# Charging Behavior Analysis Platform

## 项目状态

当前项目已经同时支持两条运行路径：

- `local`：本地模拟模式，默认可直接启动，用于页面演示、接口联调、RBAC、个人中心、审计日志和图表展示。
- `cluster`：大数据接入模式，Spring Boot 负责写 Kafka、查 Hive/Spark、展示系统状态；Flink 和 Spark 作业默认由 Ubuntu 集群外部管理。

## 本地模拟运行

1. 运行测试

```bash
mvn test
```

2. 打包

```bash
mvn -DskipTests package
```

3. 启动本地模式

```bash
java -jar target/charging-behavior-analysis-1.0.0.jar --spring.profiles.active=local
```

4. 打开页面

```text
http://localhost:8080/login.html
```

## 演示账号

- `admin / admin123`
- `grid / grid123`
- `pile / pile123`

## 大数据模式接入约定

- 打开大数据模式需要：

```yaml
cluster:
  mode: bigdata
  enabled: true
  job-control: external
```

- `cluster.job-control=external` 表示 Flink 和 Spark 作业由 Ubuntu 集群脚本或命令单独启动，Spring Boot 不再负责提交和停止这些作业。
- `/api/analysis/*` 在大数据模式下会切到 Spark/Hive 查询路径，主查询表默认是 `charging_analysis.dwd_charging_event`。
- 表名可以通过 `application-cluster.yml` 中的 `analysis.bigdata.*` 配置覆盖。
- `/api/data/simulate`、`/api/data/upload`、`/api/data/event`、`/api/data/events` 在大数据模式下会把数据写入 Kafka，但不会再写本地内存数据。
- 页面在大数据模式下会提示异步处理，需要等待 Kafka -> Flink -> Hudi/Hive -> Spark 查询链路更新后再刷新看板。

## 集群模式启动前必须完成

1. 启动 ZooKeeper、HDFS、YARN、Hive、Kafka、Flink、Spark on YARN。
2. 创建 HDFS 目录：

```bash
hdfs dfs -mkdir -p /warehouse/charging_analysis/dwd
hdfs dfs -mkdir -p /warehouse/charging_analysis/dws
hdfs dfs -mkdir -p /warehouse/charging_analysis/ads
hdfs dfs -mkdir -p /warehouse/hudi/charging_ods
```

3. 执行库表初始化：

```bash
hive -f scripts/hive-init.sql
```

4. 确保外部链路已经把数据写入：

- Hudi ODS：`charging_ods`
- DWD：`charging_analysis.dwd_charging_event`
- ADS 预测表：`charging_analysis.ads_charging_prediction`（如果还没产出，预测接口仍返回模拟结果）

5. 使用 `application-cluster.yml` 填入真实地址：

- HDFS URI
- Kafka bootstrap servers
- Hive metastore URI
- Hive JDBC URL / 用户名 / 密码
- Flink Web UI URL
- Spark master / deploy mode
- `analysis.bigdata.*` 表名

## 主要接口

### 系统与状态

- `GET /api/system/health`
- `GET /api/system/info`
- `GET /api/system/status`
- `GET /api/cluster/status`
- `GET /api/cluster/test/all`

### 数据入口

- `POST /api/data/simulate`
- `POST /api/data/upload`
- `POST /api/data/event`
- `POST /api/data/events`

### 分析

- `GET /api/analysis/overview`
- `GET /api/analysis/time-slot`
- `GET /api/analysis/province`
- `GET /api/analysis/city`
- `GET /api/analysis/vehicle-type`
- `GET /api/analysis/user-type`
- `GET /api/analysis/vehicle-brand`
- `GET /api/analysis/season`
- `GET /api/analysis/holiday`
- `GET /api/analysis/hourly-distribution`
- `GET /api/analysis/daily-trend`
- `GET /api/analysis/events`

### 认证与权限

- `POST /api/auth/login`
- `POST /api/auth/logout`
- `GET /api/profile/me`
- `PUT /api/profile/me`
- `POST /api/profile/password`
- `GET /api/audit/logs`

### 预测

- `GET /api/prediction/daily`
- `GET /api/prediction/hourly`
- `GET /api/prediction/weekly`
- `GET /api/prediction/station-load`
- `GET /api/prediction/metrics`

## 说明

- 本地模式依然是最稳定的演示入口。
- 大数据模式已经完成系统接入层改造，但最终是否出数取决于 Ubuntu 集群中的 Kafka/Flink/Hudi/Hive/Spark 链路和项目库表是否已经初始化完成。
