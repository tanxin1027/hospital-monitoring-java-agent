package com.hospital.monitoring.agent.service;

import com.hospital.monitoring.agent.config.MonitoringConfig;
import com.hospital.monitoring.agent.model.MysqlMetricDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;

/**
 * MySQL metrics collector using direct database connection
 */
@Service
public class MysqlMetricsCollector {
    
    @Autowired
    private MonitoringConfig monitoringConfig;
    
    public MysqlMetricDto collectMysqlMetrics() {
        MysqlMetricDto dto = new MysqlMetricDto();
        
        try {
            dto.setHostName(InetAddress.getLocalHost().getHostName());
        } catch (UnknownHostException e) {
            dto.setHostName("unknown");
        }
        
        // If MySQL monitoring is not enabled, return empty DTO
        if (!monitoringConfig.getMysql().isEnabled()) {
            return null;
        }
        
        Connection connection = null;
        Statement statement = null;
        ResultSet resultSet = null;
        
        try {
            // Build connection URL
            String url = String.format("jdbc:mysql://%s:%d/",
                    monitoringConfig.getMysql().getHost(),
                    monitoringConfig.getMysql().getPort());
            
            Properties props = new Properties();
            props.setProperty("user", monitoringConfig.getMysql().getUsername());
            props.setProperty("password", monitoringConfig.getMysql().getPassword());
            props.setProperty("connectTimeout", "5000");
            props.setProperty("socketTimeout", "5000");
            
            connection = DriverManager.getConnection(url, props);
            statement = connection.createStatement();
            
            // Get global status variables
            resultSet = statement.executeQuery("SHOW GLOBAL STATUS");
            while (resultSet.next()) {
                String variable = resultSet.getString(1);
                String value = resultSet.getString(2);
                
                switch (variable) {
                    case "Connections":
                        dto.setConnections(Integer.parseInt(value));
                        break;
                    case "Threads_connected":
                        dto.setThreadsConnected(Integer.parseInt(value));
                        break;
                    case "Threads_running":
                        dto.setThreadsRunning(Integer.parseInt(value));
                        break;
                    case "Questions":
                        dto.setQuestions(Long.parseLong(value));
                        break;
                    case "Slow_queries":
                        dto.setSlowQueries(Long.parseLong(value));
                        break;
                    case "Uptime":
                        dto.setUptime(Integer.parseInt(value));
                        break;
                }
            }
            
            // Get buffer pool hit rate
            resultSet = statement.executeQuery(
                "SELECT IFNULL(ROUND((1 - (SUM(IF(variable_name = 'Innodb_buffer_pool_reads', variable_value, 0)) / " +
                "SUM(IF(variable_name IN ('Innodb_buffer_pool_read_requests'), variable_value, 0)))) * 100, 0) AS hit_rate " +
                "FROM information_schema.GLOBAL_STATUS " +
                "WHERE variable_name IN ('Innodb_buffer_pool_reads', 'Innodb_buffer_pool_read_requests')");
            
            if (resultSet.next()) {
                dto.setBufferPoolHitRate(resultSet.getDouble("hit_rate"));
            }
            
            // Set database name
            dto.setDatabaseName(monitoringConfig.getMysql().getDatabase());
            
        } catch (Exception e) {
            // Log error but don't throw - agent should continue running
            System.err.println("Failed to collect MySQL metrics: " + e.getMessage());
            return null;
        } finally {
            try {
                if (resultSet != null) resultSet.close();
                if (statement != null) statement.close();
                if (connection != null) connection.close();
            } catch (Exception e) {
                // Ignore close errors
            }
        }
        
        return dto;
    }
}