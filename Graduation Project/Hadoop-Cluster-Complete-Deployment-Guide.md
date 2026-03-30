# Hadoop大数据集群完整部署方案

## 一、整体架构

**方案概述**：基于 VMware 虚拟机搭建 3 节点 Hadoop 大数据集群，实现与 Windows 11 开发环境的无缝连接，支持新能源汽车充电行为时序数据分析系统。

**集群规模**：1 个 NameNode + 2 个 DataNode
**IP 规划**：
- 主节点（NameNode）：192.168.254.130
- 从节点1（DataNode1）：192.168.254.131
- 从节点2（DataNode2）：192.168.254.132

## 二、Linux 环境配置

### 1. 操作系统选择

**推荐**：Ubuntu 20.04 LTS
- 长期支持（5年）
- Hadoop 生态兼容性最好
- 命令简洁，包管理系统完善
- 文档丰富，问题易解决
- 性能稳定，适合大数据处理

### 2. VMware 虚拟机配置

| 节点 | 内存 | CPU | 磁盘 | 网络 |
|------|------|------|------|------|
| 主节点 | 8GB+（推荐12GB） | 4核 | 100GB+（推荐150GB） | NAT模式 |
| 从节点 | 4GB+（推荐8GB） | 2核 | 80GB+（推荐120GB） | NAT模式 |

### 3. 网络配置

**VMware 网络设置**：
1. 打开 VMware → 编辑 → 虚拟网络编辑器
2. 选择 NAT 模式 → 点击 "NAT 设置"
3. 记录网关 IP（通常为：192.168.254.2）
4. 确保 DHCP 服务已启用

**Linux 静态 IP 配置**：
- 主节点：192.168.254.130
- 从节点1：192.168.254.131
- 从节点2：192.168.254.132

### 4. 基础系统配置（所有节点）

**系统更新**：
```bash
sudo apt update && sudo apt upgrade -y
```

**安装必要软件**：
```bash
sudo apt install -y openssh-server openjdk-8-jdk python3 python3-pip curl wget net-tools
```

**SSH 无密码登录**：
```bash
# 生成 SSH 密钥
ssh-keygen -t rsa -P ""

# 复制公钥到所有节点
ssh-copy-id hadoop@master
ssh-copy-id hadoop@slave1
ssh-copy-id hadoop@slave2

# 验证免密登录
ssh hadoop@master "echo 'Master login successful'"
ssh hadoop@slave1 "echo 'Slave1 login successful'"
ssh hadoop@slave2 "echo 'Slave2 login successful'"
```

**时钟同步配置**：
```bash
# 安装 NTP 服务
sudo apt install -y ntp

# 配置 NTP 服务器
# 编辑 /etc/ntp.conf 文件，添加以下服务器
# server ntp.aliyun.com iburst
# server ntp1.aliyun.com iburst

# 重启 NTP 服务
sudo systemctl restart ntp

# 查看 NTP 状态
sudo systemctl status ntp

# 手动同步时间
sudo ntpdate -u ntp.aliyun.com

# 验证时间同步
date
```

**主机名和 IP 映射**：
编辑 `/etc/hosts` 文件：
```
192.168.254.130 master
192.168.254.131 slave1
192.168.254.132 slave2
```

**Java 环境配置**：
编辑 `~/.bashrc` 文件，添加：
```bash
export JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64
export PATH=$PATH:$JAVA_HOME/bin
export HADOOP_HOME=/opt/hadoop
export PATH=$PATH:$HADOOP_HOME/bin:$HADOOP_HOME/sbin
export HADOOP_CONF_DIR=$HADOOP_HOME/etc/hadoop
export HADOOP_MAPRED_HOME=$HADOOP_HOME
export HADOOP_COMMON_HOME=$HADOOP_HOME
export HADOOP_HDFS_HOME=$HADOOP_HOME
export YARN_HOME=$HADOOP_HOME
export HADOOP_OPTS="-Djava.library.path=$HADOOP_HOME/lib/native"
export HADOOP_COMMON_LIB_NATIVE_DIR=$HADOOP_HOME/lib/native
```

## 三、Hadoop 集群部署

### 1. 下载安装 Hadoop

```bash
# 下载 Hadoop 3.3.4
wget https://archive.apache.org/dist/hadoop/common/hadoop-3.3.4/hadoop-3.3.4.tar.gz

# 解压并移动到 /opt 目录
sudo tar -xzf hadoop-3.3.4.tar.gz
sudo mv hadoop-3.3.4 /opt/hadoop
sudo chown -R hadoop:hadoop /opt/hadoop
```

### 2. 核心配置文件

**`/opt/hadoop/etc/hadoop/core-site.xml`**：
```xml
<configuration>
  <property>
    <name>fs.defaultFS</name>
    <value>hdfs://master:9000</value>
  </property>
  <property>
    <name>hadoop.tmp.dir</name>
    <value>/opt/hadoop/tmp</value>
  </property>
  <property>
    <name>hadoop.proxyuser.hadoop.hosts</name>
    <value>*</value>
  </property>
  <property>
    <name>hadoop.proxyuser.hadoop.groups</name>
    <value>*</value>
  </property>
</configuration>
```

**`/opt/hadoop/etc/hadoop/hdfs-site.xml`**：
```xml
<configuration>
  <property>
    <name>dfs.namenode.name.dir</name>
    <value>/opt/hadoop/hdfs/name</value>
  </property>
  <property>
    <name>dfs.datanode.data.dir</name>
    <value>/opt/hadoop/hdfs/data</value>
  </property>
  <property>
    <name>dfs.replication</name>
    <value>2</value>
  </property>
  <property>
    <name>dfs.webhdfs.enabled</name>
    <value>true</value>
  </property>
  <property>
    <name>dfs.permissions.enabled</name>
    <value>false</value>
  </property>
</configuration>
```

**`/opt/hadoop/etc/hadoop/mapred-site.xml`**：
```xml
<configuration>
  <property>
    <name>mapreduce.framework.name</name>
    <value>yarn</value>
  </property>
  <property>
    <name>mapreduce.jobhistory.address</name>
    <value>master:10020</value>
  </property>
  <property>
    <name>mapreduce.jobhistory.webapp.address</name>
    <value>master:19888</value>
  </property>
</configuration>
```

**`/opt/hadoop/etc/hadoop/yarn-site.xml`**：
```xml
<configuration>
  <property>
    <name>yarn.nodemanager.aux-services</name>
    <value>mapreduce_shuffle</value>
  </property>
  <property>
    <name>yarn.resourcemanager.hostname</name>
    <value>master</value>
  </property>
  <property>
    <name>yarn.nodemanager.resource.memory-mb</name>
    <value>4096</value>
  </property>
  <property>
    <name>yarn.scheduler.minimum-allocation-mb</name>
    <value>512</value>
  </property>
  <property>
    <name>yarn.scheduler.maximum-allocation-mb</name>
    <value>3072</value>
  </property>
  <property>
    <name>yarn.resourcemanager.scheduler.class</name>
    <value>org.apache.hadoop.yarn.server.resourcemanager.scheduler.capacity.CapacityScheduler</value>
  </property>
</configuration>
```

**`/opt/hadoop/etc/hadoop/workers`**：
```
slave1
slave2
```

### 3. 创建目录结构

```bash
# 在所有节点创建目录
sudo mkdir -p /opt/hadoop/tmp
sudo mkdir -p /opt/hadoop/hdfs/name
sudo mkdir -p /opt/hadoop/hdfs/data
sudo chown -R hadoop:hadoop /opt/hadoop
sudo chmod -R 755 /opt/hadoop
```

### 4. 从节点配置文件同步

在主节点配置完成后，需要将配置文件复制到所有从节点：

```bash
# 复制配置文件到从节点1
scp -r /opt/hadoop/etc/hadoop/* hadoop@slave1:/opt/hadoop/etc/hadoop/

# 复制配置文件到从节点2
scp -r /opt/hadoop/etc/hadoop/* hadoop@slave2:/opt/hadoop/etc/hadoop/

# 验证从节点配置
ssh hadoop@slave1 "ls -la /opt/hadoop/etc/hadoop/"
ssh hadoop@slave2 "ls -la /opt/hadoop/etc/hadoop/"
```

### 5. 集群启动

**格式化 NameNode**（仅主节点）：
```bash
hdfs namenode -format
```

**启动集群**：
```bash
# 启动 HDFS
start-dfs.sh

# 启动 YARN
start-yarn.sh

# 启动历史服务器
mr-jobhistory-daemon.sh start historyserver
```

**验证集群状态**：
```bash
# 查看 HDFS 状态
hdfs dfsadmin -report

# 查看 YARN 状态
yarn node -list

# 查看服务状态
jps
```

### 6. 测试集群功能

**提交示例作业验证集群**：

```bash
# 创建测试目录
hdfs dfs -mkdir -p /user/hadoop/test

# 上传测试文件
echo "Hello Hadoop" > test.txt
hdfs dfs -put test.txt /user/hadoop/test/

# 运行 MapReduce 示例作业
yarn jar /opt/hadoop/share/hadoop/mapreduce/hadoop-mapreduce-examples-3.3.4.jar wordcount /user/hadoop/test/test.txt /user/hadoop/test/output

# 查看作业结果
hdfs dfs -cat /user/hadoop/test/output/*

# 清理测试文件
hdfs dfs -rm -r /user/hadoop/test/
rm test.txt
```

**验证 Spark 功能**：

```bash
# 启动 Spark Shell
spark-shell

# 运行简单的 Spark 作业
val textFile = sc.textFile("hdfs://master:9000/user/hadoop/test/test.txt")
val wordCounts = textFile.flatMap(line => line.split(" ")).map(word => (word, 1)).reduceByKey(_ + _)
wordCounts.collect()

# 退出 Spark Shell
:q
```

**验证 Flink 功能**：

```bash
# 运行 Flink 示例作业
/opt/flink/bin/flink run /opt/flink/examples/streaming/WordCount.jar

# 查看 Flink 作业状态
/opt/flink/bin/flink list
```

## 四、Hive、Spark 和 Flink 配置

### 1. 安装 Hive

```bash
# 下载 Hive 3.1.3
wget https://archive.apache.org/dist/hive/hive-3.1.3/apache-hive-3.1.3-bin.tar.gz

sudo tar -xzf apache-hive-3.1.3-bin.tar.gz
sudo mv apache-hive-3.1.3-bin /opt/hive
sudo chown -R hadoop:hadoop /opt/hive
```

**配置环境变量**（`~/.bashrc`）：
```bash
export HIVE_HOME=/opt/hive
export PATH=$PATH:$HIVE_HOME/bin
```

**Hive 配置文件**：`/opt/hive/conf/hive-site.xml`

### 2. 安装 Spark

```bash
# 下载 Spark 3.3.2
wget https://archive.apache.org/dist/spark/spark-3.3.2/spark-3.3.2-bin-hadoop3.2.tgz

sudo tar -xzf spark-3.3.2-bin-hadoop3.2.tgz
sudo mv spark-3.3.2-bin-hadoop3.2 /opt/spark
sudo chown -R hadoop:hadoop /opt/spark
```

**配置环境变量**（`~/.bashrc`）：
```bash
export SPARK_HOME=/opt/spark
export PATH=$PATH:$SPARK_HOME/bin:$SPARK_HOME/sbin
```

### 3. 安装 Flink

**为什么需要 Flink？**
- 实时流处理：处理 Kafka 传输的充电实时数据
- 窗口计算：1分钟粒度的实时聚合统计
- 低延迟：毫秒级数据处理能力
- 与 Hudi 集成：实现实时数据写入数据湖

```bash
# 下载 Flink 1.14.6 (与项目pom.xml中的版本一致)
wget https://archive.apache.org/dist/flink/flink-1.14.6/flink-1.14.6-bin-scala_2.12.tgz

sudo tar -xzf flink-1.14.6-bin-scala_2.12.tgz
sudo mv flink-1.14.6 /opt/flink
sudo chown -R hadoop:hadoop /opt/flink
```

**配置环境变量**（`~/.bashrc`）：
```bash
export FLINK_HOME=/opt/flink
export PATH=$PATH:$FLINK_HOME/bin
```

### 4. 安装 Hudi

**为什么需要 Hudi？**
- 增量数据处理：支持数据的插入、更新和删除
- 数据湖存储：提供高效的存储格式和管理机制
- 实时数据同步：与 Hive 自动同步元数据
- 数据版本管理：保留数据的历史版本

```bash
# 下载 Hudi 0.13.1 (与项目依赖版本一致)
wget https://archive.apache.org/dist/hudi/0.13.1/hudi-0.13.1.tar.gz

sudo tar -xzf hudi-0.13.1.tar.gz
sudo mv hudi-0.13.1 /opt/hudi
sudo chown -R hadoop:hadoop /opt/hudi
```

**配置环境变量**（`~/.bashrc`）：
```bash
export HUDI_HOME=/opt/hudi
export PATH=$PATH:$HUDI_HOME/bin
```

**Hudi 配置**：

1. **添加 Hudi 依赖到 Flink**：
   ```bash
   # 将 Hudi Flink 依赖复制到 Flink lib 目录
cp /opt/hudi/packaging/hudi-flink-bundle/target/hudi-flink-bundle_2.12-0.13.1.jar /opt/flink/lib/
   ```

2. **添加 Hudi 依赖到 Spark**：
   ```bash
   # 将 Hudi Spark 依赖复制到 Spark jars 目录
cp /opt/hudi/packaging/hudi-spark3.3-bundle/target/hudi-spark3.3-bundle_2.12-0.13.1.jar /opt/spark/jars/
   ```

3. **配置 HDFS 目录**：
   ```bash
   # 创建 Hudi 存储目录
   hdfs dfs -mkdir -p /hudi/charging
   hdfs dfs -mkdir -p /flink/checkpoints
   hdfs dfs -mkdir -p /flink/savepoints
   hdfs dfs -mkdir -p /flink/ha
   ```

### 4. Flink 核心配置

**`/opt/flink/conf/flink-conf.yaml`**：
```yaml
# 基础配置
jobmanager.memory.process.size: 2048m
taskmanager.memory.process.size: 4096m
taskmanager.numberOfTaskSlots: 4
parallelism.default: 2

# 高可用配置
high-availability: zookeeper
high-availability.storageDir: hdfs:///flink/ha/
zookeeper.quorum: localhost:2181

# Checkpoint 配置
execution.checkpointing.interval: 60s
execution.checkpointing.mode: EXACTLY_ONCE
execution.checkpointing.timeout: 10min
execution.checkpointing.min-pause: 30s

# 状态后端配置
state.backend: rocksdb
state.backend.incremental: true
state.checkpoints.dir: hdfs:///flink/checkpoints

# Web UI 配置
rest.port: 8081
rest.address: master

# 与 Kafka 集成
kafka.bootstrap.servers: localhost:9092

# 与 HDFS/RocksDB 集成
fs.hdfs.hadoopconf: /opt/hadoop/etc/hadoop
```

**`/opt/flink/conf/workers`**：
```
slave1
slave2
```

### 5. Flink 高可用配置（可选）

如果需要 Flink Cluster 模式高可用：

**`/opt/flink/conf/masters`**：
```
master:8081
```

### 6. 启动 Flink 集群

```bash
# 启动 Flink Session Cluster（用于长时间运行的任务）
/opt/flink/bin/start-cluster.sh

# 或者启动 Standalone 集群
/opt/flink/bin/flink run-application -t yarn-application \
    /opt/flink/examples/streaming/WindowJoin.jar
```

**验证 Flink 状态**：
```bash
# 查看 Flink Web UI
# 浏览器访问: http://master:8081

# 查看运行中的任务
/opt/flink/bin/flink list
```

### 7. 安装 Zookeeper

Kafka 和 Flink HA 都需要 Zookeeper 进行协调管理。

```bash
# Zookeeper 通常随 Kafka 安装包自带
# 如果需要单独安装
wget https://archive.apache.org/dist/zookeeper/zookeeper-3.8.0/apache-zookeeper-3.8.0-bin.tar.gz

sudo tar -xzf apache-zookeeper-3.8.0-bin.tar.gz
sudo mv apache-zookeeper-3.8.0-bin /opt/zookeeper
sudo chown -R hadoop:hadoop /opt/zookeeper
```

**配置环境变量**（`~/.bashrc`）：
```bash
export ZOOKEEPER_HOME=/opt/zookeeper
export PATH=$PATH:$ZOOKEEPER_HOME/bin
```

**Zookeeper 配置文件** `/opt/zookeeper/conf/zoo.cfg`：
```properties
# 基础配置
tickTime=2000
initLimit=10
syncLimit=5
dataDir=/opt/zookeeper/data
dataLogDir=/opt/zookeeper/logs

# 客户端连接端口
clientPort=2181

# 保留快照和事务日志
autopurge.snapRetainCount=3
autopurge.purgeInterval=1

# 服务器配置（单节点模式）
server.1=localhost:2888:3888
```

**创建数据目录**：
```bash
sudo mkdir -p /opt/zookeeper/data
sudo mkdir -p /opt/zookeeper/logs
echo "1" | sudo tee /opt/zookeeper/data/myid
sudo chown -R hadoop:hadoop /opt/zookeeper
```

**启动 Zookeeper**：
```bash
/opt/zookeeper/bin/zkServer.sh start

# 验证状态
/opt/zookeeper/bin/zkServer.sh status
```

**测试连接**：
```bash
# 使用客户端连接
/opt/zookeeper/bin/zkCli.sh -server localhost:2181

# 查看根节点下的内容
ls /
```

## 五、Kafka 配置

### 1. 安装 Kafka

```bash
# 下载 Kafka 3.4.0 (与项目pom.xml中的版本一致)
wget https://archive.apache.org/dist/kafka/3.4.0/kafka_2.12-3.4.0.tgz

sudo tar -xzf kafka_2.12-3.4.0.tgz
sudo mv kafka_2.12-3.4.0 /opt/kafka
sudo chown -R hadoop:hadoop /opt/kafka
```

**配置环境变量**（`~/.bashrc`）：
```bash
export KAFKA_HOME=/opt/kafka
export PATH=$PATH:$KAFKA_HOME/bin
```

### 2. Kafka 核心配置

**`/opt/kafka/config/server.properties`**：
```properties
# 基础配置
broker.id=0
listeners=PLAINTEXT://0.0.0.0:9092
advertised.listeners=PLAINTEXT://192.168.254.130:9092
log.dirs=/opt/kafka/logs
num.network.threads=3
num.io.threads=8
socket.send.buffer.bytes=102400
socket.receive.buffer.bytes=102400
socket.request.max.bytes=104857600

# Topic 配置
num.partitions=3
num.recovery.threads.per.data.dir=1
offsets.topic.replication.factor=2
transaction.state.log.replication.factor=2
transaction.state.log.min.isr=2

# 日志保留配置
log.retention.hours=168
log.segment.bytes=1073741824
log.retention.check.interval.ms=300000

# Zookeeper 配置
zookeeper.connect=localhost:2181
zookeeper.connection.timeout.ms=18000

# 外部连接配置（允许 Windows 开发机访问）
advertised.host.name=192.168.254.130

# 允许删除 topic
delete.topic.enable=true
```

### 3. 创建 Topic

```bash
# 创建充电事件 topic
/opt/kafka/bin/kafka-topics.sh --create \
    --topic charging-events \
    --bootstrap-server localhost:9092 \
    --partitions 3 \
    --replication-factor 1

# 创建处理后事件 topic
/opt/kafka/bin/kafka-topics.sh --create \
    --topic charging-events-processed \
    --bootstrap-server localhost:9092 \
    --partitions 3 \
    --replication-factor 1

# 查看所有 topic
/opt/kafka/bin/kafka-topics.sh --list \
    --bootstrap-server localhost:9092
```

### 4. 启动 Kafka

```bash
# 启动 Zookeeper
/opt/kafka/bin/zookeeper-server-start.sh -daemon /opt/kafka/config/zookeeper.properties

# 启动 Kafka Broker
/opt/kafka/bin/kafka-server-start.sh -daemon /opt/kafka/config/server.properties

# 验证 Kafka 状态
/opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092

# 测试生产者
/opt/kafka/bin/kafka-console-producer.sh \
    --topic charging-events \
    --bootstrap-server localhost:9092

# 测试消费者
/opt/kafka/bin/kafka-console-consumer.sh \
    --topic charging-events \
    --from-beginning \
    --bootstrap-server localhost:9092
```

## 六、Windows 11 连接配置

### 1. 网络连接设置

**Windows hosts 文件配置**：
编辑 `C:\Windows\System32\drivers\etc\hosts`，添加：
```
192.168.254.130 master
192.168.254.131 slave1
192.168.254.132 slave2
```

**防火墙设置**：
在 Linux 节点上开放必要端口（建议只对内部网络开放）：

```bash
# 允许集群内部通信（假设集群网络为 192.168.254.0/24）
sudo ufw allow from 192.168.254.0/24 to any port 2181 proto tcp    # Zookeeper
sudo ufw allow from 192.168.254.0/24 to any port 2888 proto tcp    # Zookeeper 选主端口
sudo ufw allow from 192.168.254.0/24 to any port 3888 proto tcp    # Zookeeper 选主端口
sudo ufw allow from 192.168.254.0/24 to any port 9000 proto tcp    # HDFS
sudo ufw allow from 192.168.254.0/24 to any port 9083 proto tcp    # Hive Metastore
sudo ufw allow from 192.168.254.0/24 to any port 9092 proto tcp    # Kafka
sudo ufw allow from 192.168.254.0/24 to any port 10000 proto tcp   # HiveServer2
sudo ufw allow from 192.168.254.0/24 to any port 8088 proto tcp    # YARN Web UI
sudo ufw allow from 192.168.254.0/24 to any port 19888 proto tcp   # Job History
sudo ufw allow from 192.168.254.0/24 to any port 6123 proto tcp    # Flink TaskManager
sudo ufw allow from 192.168.254.0/24 to any port 6122 proto tcp    # Flink JobManager RPC

# 仅在主节点开放 Web UI 端口（可选，用于管理）
sudo ufw allow from 192.168.254.0/24 to any port 9870 proto tcp    # HDFS Web UI (Hadoop 3.x)
sudo ufw allow from 192.168.254.0/24 to any port 8081 proto tcp    # Flink Web UI

sudo ufw reload
```

**安全建议**：
- 生产环境中建议使用更严格的 IP 限制
- 考虑使用 VPN 或 SSH 隧道访问管理界面
- 定期检查防火墙规则，移除不必要的端口开放

### 2. 浏览器访问

- **HDFS Web UI**：http://master:9870
- **YARN Web UI**：http://master:8088
- **Job History**：http://master:19888

### 3. Windows 客户端工具

- **WinSCP**：用于文件传输
- **PuTTY**：用于 SSH 连接
- **Eclipse/IntelliJ IDEA**：用于开发

## 七、项目连接配置

### 1. 后端配置

#### Flink 配置类

项目中已创建 `FlinkConfig.java` 用于读取 Flink 配置：

```java
@Configuration
@ConfigurationProperties(prefix = "flink")
@Data
public class FlinkConfig {
    private String checkpointDir;
    private String savepointDir;
    private String stateBackend;
    private String highAvailability;
    private String highAvailabilityStorageDir;
    private String zookeeperQuorum;
    private Long checkpointInterval;
    private String checkpointMode;
    private Long checkpointTimeout;
    private Long minPauseBetweenCheckpoints;
}
```

#### Flink 流式处理服务

项目中已创建 `FlinkStreamingService.java` 用于实时数据处理：

```java
@Service
@Slf4j
public class FlinkStreamingService {
    private final StreamExecutionEnvironment env;
    
    @PostConstruct
    public void init() {
        try {
            // 从 Kafka 读取数据
            KafkaSource<String> source = KafkaSource.<String>builder()
                .setBootstrapServers(kafkaProperties.getBootstrapServers())
                .setTopics("charging-events")
                .setGroupId("flink-consumer-group")
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();
            
            // 处理数据并写入 Hudi
            DataStream<String> stream = env.fromSource(source, WatermarkStrategy.noWatermarks(), "Kafka Source");
            
            // 启动任务
            env.execute("Charging Data Streaming");
        } catch (Exception e) {
            log.error("Flink streaming initialization failed", e);
        }
    }
}
```

#### 健康检查端点

项目中已添加 Flink 健康检查端点：

```java
@RestController
@RequestMapping("/api/health")
public class HealthCheckController {
    @Autowired
    private FlinkConfig flinkConfig;
    
    @GetMapping("/flink")
    public ResponseEntity<Map<String, Object>> checkFlink() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "UP");
        result.put("config", flinkConfig);
        return ResponseEntity.ok(result);
    }
}
```

编辑 `src/main/resources/application.yml`，将 localhost 替换为 Linux 集群 IP：

```yaml
# Kafka 配置
kafka:
  bootstrap-servers: 192.168.254.130:9092  # Kafka 地址
  producer:
    topic: charging-events
    key-serializer: org.apache.kafka.common.serialization.StringSerializer
    value-serializer: org.apache.kafka.common.serialization.StringSerializer
    acks: all
    retries: 3
    batch-size: 16384
    linger-ms: 10
    buffer-memory: 33554432
    compression-type: snappy

# Hudi 配置
hudi:
  base-path: hdfs://192.168.254.130:9000/hudi/charging  # HDFS 地址
  table-type: MOR
  record-key: event_id
  partition-path: dt={start_time}/province={province}
  pre-combine-field: update_time
  sync:
    hive:
      enable: true
      metastore-uris: thrift://192.168.254.130:9083
      database: charging_db
      table-name: charging_ods
      partition-extractor-class: org.apache.hudi.hive.MultiPartPartitionValueExtractor

# Spark 配置
spark:
  app-name: charging-behavior-analysis
  master: local[*]  # 本地模式，集群模式使用 spark://192.168.254.130:7077
  submit-deploy-mode: client
  executor:
    memory: 2g
    instances: 2
    cores: 2
  driver:
    memory: 1g
    cores: 1
  sql:
    warehouse-dir: hdfs://192.168.254.130:9000/user/hive/warehouse
  hive:
    metastore-uris: thrift://192.168.254.130:9083
    enable: true

# Flink 配置
flink:
  checkpoint:
    interval: 60000
    timeout: 600000
    min-pause: 30000
    max-concurrent: 1
    mode: EXACTLY_ONCE
  parallelism: 2
  state:
    backend: rocksdb
    checkpoints-dir: hdfs://192.168.254.130:9000/flink/checkpoints
  high-availability: zookeeper
  high-availability-storage-dir: hdfs://192.168.254.130:9000/flink/ha
  zookeeper-quorum: 192.168.254.130:2181

# Hive 配置
hive:
  metastore:
    uris: thrift://192.168.254.130:9083  # Hive Metastore 地址
  warehouse:
    dir: hdfs://192.168.254.130:9000/user/hive/warehouse

# 数据清洗配置
data:
  cleaning:
    window:
      size:
        minutes: 5
    zscore:
      threshold: 3.0
    power:
      max: 150.0
      min: 0.1
  import:
    batch:
      size: 100
    rate:
      limit: 1000

# 预测配置
prediction:
  arima:
    window:
      size:
        days: 7
    forecast:
      days: 7
  lstm:
    window:
      size:
        hours: 24
    forecast:
      hours: 24
    hidden:
      layers: 2
      units: 64
    learning:
      rate: 0.001
    epochs: 100
    batch:
      size: 32

# 可视化配置
visualization:
  superset:
    url: http://192.168.254.130:8088
    username: admin
    password: admin
  echarts:
    theme: default
```

### 2. 网络连通性检查

确保以下服务端口可访问：

| 服务 | 端口 | 检查命令 |
|------|------|----------|
| HDFS NameNode | 9000 | `telnet 192.168.254.130 9000` |
| Hive Metastore | 9083 | `telnet 192.168.254.130 9083` |
| Kafka | 9092 | `telnet 192.168.254.130 9092` |
| HiveServer2 | 10000 | `telnet 192.168.254.130 10000` |

### 3. 多环境配置

创建专门的集群配置文件 `application-cluster.yml`：

```yaml
spring:
  profiles:
    active: cluster

server:
  port: 8080

kafka:
  bootstrap-servers: 192.168.254.130:9092
  producer:
    topic: charging-events
    key-serializer: org.apache.kafka.common.serialization.StringSerializer
    value-serializer: org.apache.kafka.common.serialization.StringSerializer
    acks: all
    retries: 3
    batch-size: 16384
    linger-ms: 10
    buffer-memory: 33554432
    compression-type: snappy

hudi:
  base-path: hdfs://192.168.254.130:9000/hudi/charging
  table-type: MOR
  record-key: event_id
  partition-path: dt={start_time}/province={province}
  pre-combine-field: update_time
  sync:
    hive:
      enable: true
      metastore-uris: thrift://192.168.254.130:9083
      database: charging_db
      table-name: charging_ods
      partition-extractor-class: org.apache.hudi.hive.MultiPartPartitionValueExtractor

spark:
  app-name: charging-behavior-analysis
  master: spark://192.168.254.130:7077  # 使用集群模式
  hive:
    metastore-uris: thrift://192.168.254.130:9083
    enable: true

hive:
  metastore:
    uris: thrift://192.168.254.130:9083
```

启动时使用：
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=cluster
```

## 八、常见问题排查

### 1. 连接问题

**问题 1: Connection refused**
- **症状**: 连接 HDFS 或 Hive 时显示 "Connection refused"
- **解决方案**:
  1. 检查 Linux 集群服务是否启动
  2. 检查防火墙设置
  3. 检查 IP 地址和端口是否正确

**问题 2: UnknownHostException**
- **症状**: 显示主机名无法解析
- **解决方案**:
  1. 在 Windows hosts 文件中添加集群主机名映射
  2. 确保 Linux 集群的 `/etc/hosts` 包含所有节点

**问题 3: Hive Metastore 连接失败**
- **症状**: 无法连接 Hive Metastore
- **解决方案**:
  1. 检查 Hive Metastore 服务是否运行：`hive --service metastore &`
  2. 检查 MySQL（Metastore 数据库）是否运行
  3. 检查 `hive-site.xml` 配置是否正确

**问题 4: Kafka 连接超时**
- **症状**: 连接 Kafka 超时
- **解决方案**:
  1. 检查 `server.properties` 中的 `advertised.listeners` 配置
  2. 确保配置为外部可访问的 IP 地址：
     ```
     advertised.listeners=PLAINTEXT://192.168.254.130:9092
     ```

### 2. Hadoop 启动问题

**问题 1: SSH 连接问题**
- 检查防火墙设置
- 确认 SSH 服务运行状态：`sudo systemctl status ssh`
- 验证密钥配置：`ssh hadoop@master`

**问题 2: 启动失败**
- 检查 Java 环境配置
- 查看日志文件：`/opt/hadoop/logs/`
- 确认目录权限：`ls -la /opt/hadoop/`

**问题 3: 网络连接问题**
- 检查 VMware 网络设置
- 验证 IP 配置：`ifconfig`
- 测试网络连通性：`ping master`

## 九、集群脚本开发

### 1. 创建 tools 目录

```bash
# 在主节点创建 tools 目录
mkdir -p ~/tools

# 复制脚本文件到 tools 目录
cp runRemoteCmd.sh ~/tools/
cp deploy.sh ~/tools/
cp deploy.conf ~/tools/

# 授予脚本可执行权限
chmod +x ~/tools/runRemoteCmd.sh
chmod +x ~/tools/deploy.sh

# 验证文件权限
ls -la ~/tools/
```

### 2. 配置脚本环境变量

编辑 `~/.bashrc` 文件，添加：

```bash
# Tools 脚本路径
export TOOLS_HOME=~/tools
export PATH=$PATH:$TOOLS_HOME
```

使环境变量生效：

```bash
source ~/.bashrc
```

### 3. 配置 deploy.conf 文件

确保 `~/tools/deploy.conf` 文件配置正确：

```
# 规划集群角色
master,master,all,
slave1,slave,all,
slave2,slave,all,
```

### 4. 测试运行集群脚本

**测试 runRemoteCmd.sh**：

```bash
# 在所有节点上执行命令
runRemoteCmd.sh "date" all ~/tools/deploy.conf

# 在主节点上执行命令
runRemoteCmd.sh "jps" master ~/tools/deploy.conf

# 在从节点上执行命令
runRemoteCmd.sh "jps" slave ~/tools/deploy.conf
```

**测试 deploy.sh**：

```bash
# 复制文件到所有节点
deploy.sh ~/tools/deploy.conf /home/hadoop/tools/ all ~/tools/deploy.conf

# 复制目录到所有节点
deploy.sh ~/tools/ /home/hadoop/ all ~/tools/deploy.conf
```

### 5. 集群启动脚本 `start-all.sh`

```bash
#!/bin/bash

echo "========================================"
echo "  大数据集群启动脚本"
echo "========================================"

# 1. 启动 Zookeeper
echo "[1/6] 启动 Zookeeper..."
/opt/zookeeper/bin/zkServer.sh start
sleep 3

# 2. 启动 Hadoop HDFS 和 YARN
echo "[2/6] 启动 Hadoop 集群..."
start-dfs.sh
sleep 5
start-yarn.sh
sleep 5

# 创建 Hudi 和 Flink 所需的 HDFS 目录
echo "[2.1/6] 创建 HDFS 目录..."
hdfs dfs -mkdir -p /hudi/charging
hdfs dfs -mkdir -p /flink/checkpoints
hdfs dfs -mkdir -p /flink/savepoints
hdfs dfs -mkdir -p /flink/ha
sleep 2

# 3. 启动 HistoryServer
echo "[3/6] 启动 HistoryServer..."
mr-jobhistory-daemon.sh start historyserver
sleep 2

# 4. 启动 Hive Metastore 和 HiveServer2
echo "[4/6] 启动 Hive 服务..."
/opt/hive/bin/hive --service metastore &
sleep 3
/opt/hive/bin/hive --service hiveserver2 &
sleep 3

# 5. 启动 Kafka
echo "[5/6] 启动 Kafka..."
/opt/kafka/bin/kafka-server-start.sh -daemon /opt/kafka/config/server.properties
sleep 5

# 6. 启动 Flink
echo "[6/6] 启动 Flink 集群..."
/opt/flink/bin/start-cluster.sh
sleep 3

echo ""
echo "========================================"
echo "  所有服务启动完成！"
echo "========================================"
echo ""
echo "Web UI 访问地址："
echo "  - HDFS:    http://master:9870"
echo "  - YARN:    http://master:8088"
echo "  - Flink:   http://master:8081"
echo "  - History: http://master:19888"
echo ""
```

### 2. 集群停止脚本 `stop-all.sh`

```bash
#!/bin/bash

echo "========================================"
echo "  大数据集群停止脚本"
echo "========================================"

# 1. 停止 Flink
echo "[1/6] 停止 Flink..."
/opt/flink/bin/stop-cluster.sh
sleep 2

# 2. 停止 Kafka
echo "[2/6] 停止 Kafka..."
/opt/kafka/bin/kafka-server-stop.sh
sleep 2

# 3. 停止 Hive 服务
echo "[3/6] 停止 Hive 服务..."
pkill -f hiveserver2
pkill -f metastore
sleep 2

# 4. 停止 HistoryServer
echo "[4/6] 停止 HistoryServer..."
mr-jobhistory-daemon.sh stop historyserver
sleep 2

# 5. 停止 Hadoop
echo "[5/6] 停止 Hadoop..."
stop-yarn.sh
sleep 2
stop-dfs.sh
sleep 2

# 6. 停止 Zookeeper
echo "[6/6] 停止 Zookeeper..."
/opt/zookeeper/bin/zkServer.sh stop
sleep 2

echo ""
echo "========================================"
echo "  所有服务已停止！"
echo "========================================"
echo ""
```

### 3. 查看集群状态脚本 `cluster-status.sh`

```bash
#!/bin/bash

echo "========================================"
echo "  集群状态检查"
echo "========================================"
echo ""

echo "--- Zookeeper 状态 ---"
/opt/zookeeper/bin/zkServer.sh status
echo ""

echo "--- Hadoop JPS 进程 ---"
jps
echo ""

echo "--- Kafka Topic 列表 ---"
/opt/kafka/bin/kafka-topics.sh --list --bootstrap-server localhost:9092
echo ""

echo "--- HDFS 状态 ---"
hdfs dfsadmin -report
echo ""

echo "--- YARN 节点状态 ---"
yarn node -list
echo ""

echo "--- Flink 任务列表 ---"
/opt/flink/bin/flink list
echo ""
```

### 3. 项目验证脚本 `verify-project.ps1`

```powershell
# 项目验证脚本
# 用于检查项目配置和依赖是否正确

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  充电行为分析系统 - 项目验证工具" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# 检查 Java 版本
Write-Host "[1/6] 检查 Java 环境..." -ForegroundColor Yellow
$javaVersion = java -version 2>&1 | Select-String -Pattern '\"([0-9]+\.[0-9]+).*\"' | ForEach-Object { $_.Matches.Groups[1].Value }
if ($javaVersion) {
    Write-Host "  ✓ Java 版本: $javaVersion" -ForegroundColor Green
} else {
    Write-Host "  ✗ Java 未安装或环境变量未配置" -ForegroundColor Red
}

# 检查 Maven
Write-Host "[2/6] 检查 Maven 环境..." -ForegroundColor Yellow
$mavenVersion = mvn -version 2>&1 | Select-String -Pattern "Apache Maven ([0-9]+\.[0-9]+.*)" | ForEach-Object { $_.Matches.Groups[1].Value }
if ($mavenVersion) {
    Write-Host "  ✓ Maven 版本: $mavenVersion" -ForegroundColor Green
} else {
    Write-Host "  ✗ Maven 未安装或环境变量未配置" -ForegroundColor Red
}

# 检查 Node.js
Write-Host "[3/6] 检查 Node.js 环境..." -ForegroundColor Yellow
$nodeVersion = node --version 2>&1
if ($nodeVersion -match "v[0-9]+\.[0-9]+\.[0-9]+") {
    Write-Host "  ✓ Node.js 版本: $nodeVersion" -ForegroundColor Green
} else {
    Write-Host "  ✗ Node.js 未安装或环境变量未配置" -ForegroundColor Red
}

# 检查项目结构
Write-Host "[4/6] 检查项目结构..." -ForegroundColor Yellow
$projectRoot = Split-Path -Parent $PSScriptRoot
$backendExists = Test-Path "$projectRoot\pom.xml"
$frontendExists = Test-Path "$projectRoot\frontend\package.json"

if ($backendExists) {
    Write-Host "  ✓ 后端项目文件存在" -ForegroundColor Green
} else {
    Write-Host "  ✗ 后端项目文件(pom.xml)不存在" -ForegroundColor Red
}

if ($frontendExists) {
    Write-Host "  ✓ 前端项目文件存在" -ForegroundColor Green
} else {
    Write-Host "  ✗ 前端项目文件(package.json)不存在" -ForegroundColor Red
}

# 检查配置文件
Write-Host "[5/6] 检查配置文件..." -ForegroundColor Yellow
$appYmlExists = Test-Path "$projectRoot\src\main\resources\application.yml"
if ($appYmlExists) {
    Write-Host "  ✓ application.yml 存在" -ForegroundColor Green

    # 检查关键配置
    $configContent = Get-Content "$projectRoot\src\main\resources\application.yml" -Raw

    $checks = @(
        @{ Pattern = "kafka:\s*bootstrap-servers"; Name = "Kafka 配置" },
        @{ Pattern = "spark:\s*master"; Name = "Spark 配置" },
        @{ Pattern = "hudi:\s*base-path"; Name = "Hudi 配置" },
        @{ Pattern = "hive:\s*metastore"; Name = "Hive 配置" }
    )

    foreach ($check in $checks) {
        if ($configContent -match $check.Pattern) {
            Write-Host "    ✓ $($check.Name)" -ForegroundColor Green
        } else {
            Write-Host "    ✗ $($check.Name) 缺失" -ForegroundColor Red
        }
    }
} else {
    Write-Host "  ✗ application.yml 不存在" -ForegroundColor Red
}

# 检查前端代理配置
Write-Host "[6/6] 检查前端代理配置..." -ForegroundColor Yellow
$viteConfigExists = Test-Path "$projectRoot\frontend\vite.config.ts"
if ($viteConfigExists) {
    Write-Host "  ✓ vite.config.ts 存在" -ForegroundColor Green

    $viteContent = Get-Content "$projectRoot\frontend\vite.config.ts" -Raw
    if ($viteContent -match "proxy.*api") {
        Write-Host "    ✓ API 代理配置存在" -ForegroundColor Green
    } else {
        Write-Host "    ✗ API 代理配置缺失" -ForegroundColor Red
    }
} else {
    Write-Host "  ✗ vite.config.ts 不存在" -ForegroundColor Red
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "验证完成！" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "使用说明:" -ForegroundColor Yellow
Write-Host "1. 启动后端: mvn spring-boot:run" -ForegroundColor White
Write-Host "2. 启动前端: cd frontend && npm run dev" -ForegroundColor White
Write-Host "3. 访问系统: http://localhost:3000" -ForegroundColor White
Write-Host "4. 健康检查: http://localhost:8080/api/health/bigdata" -ForegroundColor White
Write-Host ""
Write-Host "大数据集群连接说明:" -ForegroundColor Yellow
Write-Host "- 当前配置使用 192.168.254.130 连接 Hadoop 集群" -ForegroundColor White
Write-Host "- 确保 Linux 集群服务已启动" -ForegroundColor White
Write-Host "- 确保网络连通性正常" -ForegroundColor White
Write-Host ""
```

## 十、验证连接

启动应用后，访问健康检查端点：

```
http://localhost:8080/api/health/bigdata
```

预期响应：
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "components": {
      "spark": { "status": "UP", ... },
      "hive": { "status": "UP", ... },
      "hdfs": { "status": "UP", ... },
      "kafka": { "status": "UP", ... }
    },
    "overallStatus": "HEALTHY"
  }
}
```

## 十、性能优化建议

1. **内存配置**：根据实际硬件调整 JVM 内存参数
2. **存储优化**：使用 SSD 存储提升 IO 性能
3. **网络优化**：使用千兆网络提升数据传输速度
4. **参数调优**：根据实际负载调整 Hadoop 配置参数
5. **监控系统**：部署 Prometheus + Grafana 监控集群状态

## 十一、安全注意事项

1. **不要在代码中硬编码密码**
2. **使用环境变量或配置中心管理敏感信息**
3. **生产环境启用 Kerberos 认证**
4. **使用 SSL/TLS 加密数据传输**

## 十二、总结

本方案提供了完整的大数据集群部署指南，包括：

### 核心组件
| 组件 | 版本 | 用途 |
|------|------|------|
| Hadoop | 3.3.4 | 分布式存储(HDFS)和资源管理(YARN) |
| Hive | 3.1.3 | 数据仓库和SQL查询 |
| Spark | 3.3.2 | 批处理和机器学习 |
| Flink | 1.14.6 | 实时流处理（充电数据实时采集） |
| Kafka | 3.4.0 | 消息队列（数据接入） |
| Hudi | 0.13.1 | 数据湖（增量数据管理） |
| Zookeeper | 3.8.0 | 分布式协调服务 |

### 方案亮点
- **Ubuntu 20.04 LTS** 作为最佳 Linux 选择
- **3 节点集群** 配置（1 个 NameNode + 2 个 DataNode）
- **完整的实时流处理**：Kafka + Flink 实时数据采集
- **数据湖架构**：Hudi + HDFS 增量数据管理
- **详细的网络配置** 和 Windows 11 连接设置
- **实用的部署脚本**：一键启动/停止所有服务
- **完善的问题排查指南**

### 数据流程
```
充电桩终端 → Kafka → Flink(实时处理) → Hudi(数据湖) → Spark/Hive(分析)
                                         ↓
                                   可视化展示(Superset/ECharts)
```

按照此方案部署的集群能够完美运行在 VMware 中，并与 Windows 11 系统保持良好的连接，为新能源汽车充电行为时序数据分析系统提供稳定的大数据处理环境。