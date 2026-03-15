package com.hospital.monitoring.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Monitoring targets configuration
 */
@Data
@Component
@ConfigurationProperties(prefix = "monitoring")
public class MonitoringConfig {
    
    private SystemConfig system = new SystemConfig();
    private TomcatConfig tomcat = new TomcatConfig();
    private MysqlConfig mysql = new MysqlConfig();
    
    @Data
    public static class SystemConfig {
        private boolean enabled = true;
    }
    
    @Data
    public static class TomcatConfig {
        private boolean enabled = false;
        private String jmxHost = "localhost";
        private int jmxPort = 9999;
        private String username;
        private String password;
    }
    
    @Data
    public static class MysqlConfig {
        private boolean enabled = false;
        private String host = "localhost";
        private int port = 3306;
        private String username;
        private String password;
        private String database;
    }
}