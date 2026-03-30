#!/bin/bash

# 新能源汽车充电行为时序数据分析系统 - 集群部署脚本
# 在master节点执行

set -e

echo "=========================================="
echo "新能源汽车充电行为时序数据分析系统"
echo "集群部署脚本"
echo "=========================================="

# 配置变量
APP_NAME="charging-behavior-analysis"
APP_VERSION="1.0.0"
JAR_NAME="${APP_NAME}-${APP_VERSION}.jar"
APP_HOME="/opt/${APP_NAME}"
LOG_DIR="/var/log/${APP_NAME}"

# 检查是否在master节点执行
if [ "$(hostname)" != "master" ]; then
    echo "警告: 建议在master节点执行此脚本"
fi

echo "[1/6] 创建目录..."
sudo mkdir -p ${APP_HOME}/{scripts,logs}
sudo mkdir -p ${LOG_DIR}
sudo chown -R $(whoami):$(whoami) ${APP_HOME}
sudo chown -R $(whoami):$(whoami) ${LOG_DIR}

echo "[2/6] 创建HDFS目录..."
hdfs dfs -mkdir -p /warehouse/charging_analysis/ods
hdfs dfs -mkdir -p /warehouse/charging_analysis/dwd
hdfs dfs -mkdir -p /warehouse/charging_analysis/dws
hdfs dfs -mkdir -p /warehouse/charging_analysis/ads
hdfs dfs -mkdir -p /warehouse/hudi/charging_ods
hdfs dfs -mkdir -p /spark-history
hdfs dfs -mkdir -p /flink/checkpoints
hdfs dfs -mkdir -p /flink/savepoints
hdfs dfs -mkdir -p /flink/ha
hdfs dfs -chmod -R 777 /warehouse
hdfs dfs -chmod -R 777 /spark-history
hdfs dfs -chmod -R 777 /flink

echo "[3/6] 创建Kafka Topic..."
kafka-topics.sh --create \
    --bootstrap-server master:9092 \
    --replication-factor 3 \
    --partitions 3 \
    --topic charging-events 2>/dev/null || echo "Topic already exists"

echo "[4/6] 初始化Hive数据仓库..."
if [ -f "${APP_HOME}/scripts/hive-init.sql" ]; then
    hive -f ${APP_HOME}/scripts/hive-init.sql
else
    echo "警告: hive-init.sql 不存在，跳过Hive初始化"
fi

echo "[5/6] 创建启动脚本..."
cat > ${APP_HOME}/start-app.sh << 'STARTSCRIPT'
#!/bin/bash

APP_HOME=/opt/charging-behavior-analysis
LOG_DIR=/opt/charging-behavior-analysis/logs

# 设置Java选项
JAVA_OPTS="-Xms512m -Xmx2g"

# 设置环境变量
export HADOOP_CONF_DIR=/opt/hadoop/etc/hadoop
export YARN_CONF_DIR=/opt/hadoop/etc/hadoop
export HIVE_CONF_DIR=/opt/hive/conf

# 启动应用
nohup java $JAVA_OPTS \
    -jar ${APP_HOME}/charging-behavior-analysis-1.0.0.jar \
    --spring.config.location=${APP_HOME}/application.yml \
    > ${LOG_DIR}/application.log 2>&1 &

echo $! > ${APP_HOME}/app.pid
echo "Application started with PID: $(cat ${APP_HOME}/app.pid)"
echo "Log file: ${LOG_DIR}/application.log"
echo "Access URL: http://master:8080"
STARTSCRIPT

chmod +x ${APP_HOME}/start-app.sh

cat > ${APP_HOME}/stop-app.sh << 'STOPSCRIPT'
#!/bin/bash

APP_HOME=/opt/charging-behavior-analysis

if [ -f ${APP_HOME}/app.pid ]; then
    PID=$(cat ${APP_HOME}/app.pid)
    echo "Stopping application with PID: $PID"
    kill $PID 2>/dev/null
    sleep 3
    
    if ps -p $PID > /dev/null 2>&1; then
        echo "Force killing application..."
        kill -9 $PID 2>/dev/null
    fi
    
    rm -f ${APP_HOME}/app.pid
    echo "Application stopped"
else
    echo "PID file not found, searching for process..."
    PIDS=$(ps aux | grep "charging-behavior-analysis" | grep -v grep | awk '{print $2}')
    if [ -n "$PIDS" ]; then
        echo "Found processes: $PIDS"
        kill $PIDS 2>/dev/null
        echo "Processes killed"
    else
        echo "No running process found"
    fi
fi
STOPSCRIPT

chmod +x ${APP_HOME}/stop-app.sh

echo "[6/6] 验证部署..."
echo ""
echo "JAR文件:"
ls -la ${APP_HOME}/*.jar 2>/dev/null || echo "  未找到JAR文件，请手动上传"

echo ""
echo "配置文件:"
ls -la ${APP_HOME}/application.yml 2>/dev/null || echo "  未找到配置文件，请手动上传"

echo ""
echo "=========================================="
echo "部署准备完成!"
echo ""
echo "下一步操作:"
echo "1. 上传JAR包: scp target/${JAR_NAME} hadoop@master:${APP_HOME}/"
echo "2. 上传配置: scp application-cluster.yml hadoop@master:${APP_HOME}/application.yml"
echo "3. 启动应用: ${APP_HOME}/start-app.sh"
echo ""
echo "访问地址: http://master:8080"
echo "=========================================="