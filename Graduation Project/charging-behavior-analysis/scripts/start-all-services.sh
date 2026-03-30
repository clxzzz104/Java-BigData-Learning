#!/bin/bash

# 新能源汽车充电行为时序数据分析系统 - 启动所有大数据组件
# 在master节点执行

echo "=========================================="
echo "启动大数据集群所有组件"
echo "=========================================="

# 加载环境变量
source ~/.bashrc

# 1. 启动 ZooKeeper
echo "[1/8] 启动 ZooKeeper..."
for host in master slave1 slave2; do
    echo "  启动 $host 上的 ZooKeeper..."
    ssh $host "source ~/.bashrc && zkServer.sh start" 2>/dev/null
done
sleep 3

echo "  验证 ZooKeeper 状态..."
for host in master slave1 slave2; do
    status=$(ssh $host "zkServer.sh status 2>&1 | grep Mode" 2>/dev/null || echo "未启动")
    echo "    $host: $status"
done

# 2. 启动 HDFS
echo "[2/8] 启动 HDFS..."
start-dfs.sh
sleep 10

echo "  验证 HDFS 状态..."
hdfs haadmin -getServiceState nn1 2>/dev/null || echo "    nn1 状态检查失败"
hdfs haadmin -getServiceState nn2 2>/dev/null || echo "    nn2 状态检查失败"

# 3. 启动 YARN
echo "[3/8] 启动 YARN..."
start-yarn.sh
ssh slave1 "source ~/.bashrc && yarn --daemon start resourcemanager" 2>/dev/null
sleep 5

echo "  验证 YARN 状态..."
yarn rmadmin -getAllServiceState 2>/dev/null || echo "    YARN 状态检查失败"

# 4. 启动 JobHistoryServer
echo "[4/8] 启动 JobHistoryServer..."
mapred --daemon start historyserver

# 5. 启动 Hive
echo "[5/8] 启动 Hive..."
mkdir -p /opt/logs/hive

# 检查是否已运行
if ! pgrep -f "HiveMetaStore" > /dev/null; then
    nohup hive --service metastore > /opt/logs/hive/metastore.log 2>&1 &
    echo "  Metastore 启动中..."
    sleep 10
else
    echo "  Metastore 已在运行"
fi

if ! pgrep -f "HiveServer2" > /dev/null; then
    nohup hiveserver2 > /opt/logs/hive/hiveserver2.log 2>&1 &
    echo "  HiveServer2 启动中..."
    sleep 10
else
    echo "  HiveServer2 已在运行"
fi

# 6. 启动 Kafka
echo "[6/8] 启动 Kafka..."
for host in master slave1 slave2; do
    echo "  启动 $host 上的 Kafka..."
    ssh $host "source ~/.bashrc && kafka-server-start.sh -daemon \$KAFKA_HOME/config/server.properties" 2>/dev/null
done
sleep 5

echo "  验证 Kafka 状态..."
kafka-broker-api-versions.sh --bootstrap-server master:9092 > /dev/null 2>&1
if [ $? -eq 0 ]; then
    echo "    Kafka 连接成功"
else
    echo "    Kafka 连接失败"
fi

# 7. 启动 Flink
echo "[7/8] 启动 Flink..."
start-cluster.sh
sleep 5

echo "  验证 Flink 状态..."
curl -s http://localhost:8081/overview > /dev/null 2>&1
if [ $? -eq 0 ]; then
    echo "    Flink Web UI 可访问"
else
    echo "    Flink Web UI 不可访问"
fi

# 8. 显示进程状态
echo "[8/8] 进程状态..."
echo ""
echo "  Master 进程:"
jps | grep -E "NameNode|ResourceManager|JournalNode|ZKFC|QuorumPeerMain|RunJar|Kafka|StandaloneSessionClusterEntrypoint" | while read line; do
    echo "    $line"
done

echo ""
echo "=========================================="
echo "所有组件启动完成!"
echo ""
echo "Web UI 访问地址:"
echo "  HDFS NameNode:    http://master:9870"
echo "  YARN ResourceManager: http://master:8088"
echo "  Spark HistoryServer:  http://master:18080"
echo "  Flink Web UI:     http://master:8081"
echo "  HiveServer2:      http://master:10002"
echo "=========================================="