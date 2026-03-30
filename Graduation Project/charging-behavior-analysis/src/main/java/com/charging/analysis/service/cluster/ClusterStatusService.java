package com.charging.analysis.service.cluster;

import com.charging.analysis.config.ClusterConfig;
import com.charging.analysis.config.FlinkConfig;
import com.charging.analysis.config.HadoopConfig;
import com.charging.analysis.config.HiveConfig;
import com.charging.analysis.config.HudiConfig;
import com.charging.analysis.config.KafkaConfig;
import com.charging.analysis.config.SparkConfig;
import com.charging.analysis.service.bigdata.FlinkStreamService;
import com.charging.analysis.service.bigdata.HudiStorageService;
import com.charging.analysis.service.bigdata.SparkAnalysisService;
import lombok.extern.slf4j.Slf4j;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.apache.kafka.clients.admin.AdminClient;
import org.springframework.stereotype.Service;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Service
public class ClusterStatusService {

    private final ClusterConfig clusterConfig;
    private final HadoopConfig hadoopConfig;
    private final KafkaConfig kafkaConfig;
    private final HiveConfig hiveConfig;
    private final SparkConfig sparkConfig;
    private final FlinkConfig flinkConfig;
    private final HudiConfig hudiConfig;
    private final HudiStorageService hudiStorageService;
    private final SparkAnalysisService sparkAnalysisService;
    private final FlinkStreamService flinkStreamService;

    public ClusterStatusService(ClusterConfig clusterConfig,
                                HadoopConfig hadoopConfig,
                                KafkaConfig kafkaConfig,
                                HiveConfig hiveConfig,
                                SparkConfig sparkConfig,
                                FlinkConfig flinkConfig,
                                HudiConfig hudiConfig,
                                HudiStorageService hudiStorageService,
                                SparkAnalysisService sparkAnalysisService,
                                FlinkStreamService flinkStreamService) {
        this.clusterConfig = clusterConfig;
        this.hadoopConfig = hadoopConfig;
        this.kafkaConfig = kafkaConfig;
        this.hiveConfig = hiveConfig;
        this.sparkConfig = sparkConfig;
        this.flinkConfig = flinkConfig;
        this.hudiConfig = hudiConfig;
        this.hudiStorageService = hudiStorageService;
        this.sparkAnalysisService = sparkAnalysisService;
        this.flinkStreamService = flinkStreamService;
    }

    public Map<String, Object> getClusterStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("clusterMode", clusterConfig.getMode());
        status.put("isBigDataMode", clusterConfig.isBigDataMode());

        Map<String, Object> components = new LinkedHashMap<>();
        components.put("hdfs", checkHdfsStatus());
        components.put("kafka", checkKafkaStatus());
        components.put("hive", checkHiveStatus());
        components.put("spark", checkSparkStatus());
        components.put("flink", checkFlinkStatus());
        components.put("hudi", checkHudiStatus());
        status.put("components", components);
        return status;
    }

    public Map<String, String> getComponentStateSummary() {
        Map<String, String> summary = new LinkedHashMap<>();
        @SuppressWarnings("unchecked")
        Map<String, Object> components = (Map<String, Object>) getClusterStatus().get("components");
        if (components == null) {
            return summary;
        }

        for (Map.Entry<String, Object> entry : components.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map) {
                Object status = ((Map<?, ?>) value).get("status");
                summary.put(entry.getKey(), status == null ? "unknown" : String.valueOf(status));
            } else {
                summary.put(entry.getKey(), "unknown");
            }
        }
        return summary;
    }

    public Map<String, Object> checkHdfsStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("uri", hadoopConfig.getHdfsUri());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        try {
            Configuration conf = new Configuration(false);
            loadResource(conf, hadoopConfig.getCoreSitePath());
            loadResource(conf, hadoopConfig.getHdfsSitePath());
            if (hadoopConfig.getHdfsUri() != null && !hadoopConfig.getHdfsUri().trim().isEmpty()) {
                conf.set("fs.defaultFS", hadoopConfig.getHdfsUri());
            }
            if (hadoopConfig.getUser() != null && !hadoopConfig.getUser().trim().isEmpty()) {
                System.setProperty("HADOOP_USER_NAME", hadoopConfig.getUser());
            }

            try (FileSystem fs = FileSystem.get(conf)) {
                result.put("status", "online");
                result.put("message", "HDFS connection successful");
                result.put("resolvedUri", fs.getUri().toString());
            }
        } catch (Exception e) {
            result.put("status", "offline");
            result.put("message", "HDFS connection failed: " + e.getMessage());
        }

        return result;
    }

    public Map<String, Object> checkKafkaStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("servers", kafkaConfig.getBootstrapServers());
        result.put("topic", kafkaConfig.getTopic());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        Properties props = new Properties();
        props.put("bootstrap.servers", kafkaConfig.getBootstrapServers());
        props.put("request.timeout.ms", "5000");
        props.put("default.api.timeout.ms", "5000");

        try (AdminClient adminClient = AdminClient.create(props)) {
            List<String> topics = new ArrayList<>(adminClient.listTopics().names().get());
            result.put("status", topics.contains(kafkaConfig.getTopic()) ? "online" : "degraded");
            result.put("message", "Kafka connection successful");
            result.put("topics", topics);
        } catch (Exception e) {
            result.put("status", "offline");
            result.put("message", "Kafka connection failed: " + e.getMessage());
        }

        return result;
    }

    public Map<String, Object> checkHiveStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("jdbcUrl", hiveConfig.getJdbcUrl());
        result.put("database", hiveConfig.getDatabase());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        try {
            Class.forName(hiveConfig.getDriverClass());
            try (Connection connection = DriverManager.getConnection(
                    hiveConfig.getJdbcUrl(),
                    hiveConfig.getUsername(),
                    hiveConfig.getPassword());
                 Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SHOW TABLES")) {
                List<String> tables = new ArrayList<>();
                while (resultSet.next()) {
                    tables.add(resultSet.getString(1));
                }
                result.put("status", "online");
                result.put("message", "Hive connection successful");
                result.put("tables", tables);
            }
        } catch (Exception e) {
            result.put("status", "offline");
            result.put("message", "Hive connection failed: " + e.getMessage());
        }

        return result;
    }

    public Map<String, Object> checkSparkStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("master", sparkConfig.getMaster());
        result.put("deployMode", sparkConfig.getDeployMode());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        if (sparkAnalysisService != null) {
            result.put("status", "online");
            result.put("message", "Spark query service available");
        } else {
            result.put("status", "offline");
            result.put("message", "Spark service not available");
        }
        return result;
    }

    public Map<String, Object> checkFlinkStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("webUiUrl", flinkConfig.getWebUiUrl());
        result.put("jobControl", clusterConfig.getJobControl());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        if (clusterConfig.isExternalJobControl()) {
            result.put("status", "external_managed");
            result.put("message", "Flink jobs are managed outside Spring Boot");
            return result;
        }

        if (flinkStreamService != null) {
            result.put("status", flinkStreamService.getJobStatus());
            result.put("message", "Flink service available");
        } else {
            result.put("status", "offline");
            result.put("message", "Flink service not available");
        }
        return result;
    }

    public Map<String, Object> checkHudiStatus() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tableBasePath", hudiConfig.getTableBasePath());
        result.put("tableName", hudiConfig.getTableName());

        if (!clusterConfig.isBigDataMode()) {
            result.put("status", "simulation");
            result.put("message", "Running in simulation mode");
            return result;
        }

        if (hudiStorageService != null) {
            result.put("status", "online");
            result.put("message", "Hudi storage is reachable");
        } else {
            result.put("status", "offline");
            result.put("message", "Hudi storage service not available");
        }
        return result;
    }

    private void loadResource(Configuration conf, String path) {
        if (path == null || path.trim().isEmpty()) {
            return;
        }

        File file = new File(path);
        if (file.exists()) {
            conf.addResource(new org.apache.hadoop.fs.Path(file.getAbsolutePath()));
        } else {
            log.debug("Skipping missing Hadoop config resource: {}", path);
        }
    }
}
