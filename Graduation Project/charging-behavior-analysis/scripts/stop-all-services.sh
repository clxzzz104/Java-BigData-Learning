#!/bin/bash

# 新能源汽车充电行为时序数据分析系统 - 停止所有大数据组件
# 在master节点执行

echo "=========================================="
echo "停止大数据集群所有组件"
echo "=========================================="

# 1. 停止应用
echo "[1/7] 停止应用..."
if [ -f /opt/charging-behavior-analysis/stop-app.sh ]; then
    /opt/charging-behavior-analysis/stop-app.sh
else
    pkill -f "charging-behavior-analysis" 2>/dev/null || true
fi

# 2. 停止 Flink
echo "[2/7] 停止 Flink..."
stop-cluster.sh 2>/dev/null || true

# 3. 停止 Kafka
echo "[3/7] 停止 Kafka..."
for host in master slave1 slave2; do
    echo "  停止 $host 上的 Kafka..."
    ssh $host "kafka-server-stop.sh" 2>/dev/null || true
done
sleep 3

# 4. 停止 Hive
echo "[4/7] 停止 Hive..."
pkill -f "HiveServer2" 2>/dev/null || true
pkill -f "HiveMetaStore" 2>/dev/null || true

# 5. 停止 JobHistoryServer
echo "[5/7] 停止 JobHistoryServer..."
mapred --daemon stop historyserver 2>/dev/null || true

# 6. 停止 YARN
echo "[6/7] 停止 YARN..."
stop-yarn.sh 2>/dev/null || true

# 7. 停止 HDFS
echo "[7/7] 停止 HDFS..."
stop-dfs.sh 2>/dev/null || true

# 8. 停止 ZooKeeper
echo "[8/8] 停止 ZooKeeper..."
for host in master slave1 slave2; do
    echo "  停止 $host 上的 ZooKeeper..."
    ssh $host "zkServer.sh stop" 2>/dev/null || true
done

echo ""
echo "=========================================="
echo "所有组件已停止"
echo ""
echo "剩余Java进程:"
jps
echo "=========================================="