package com.hospital.monitoring.agent.service;

import com.hospital.monitoring.agent.config.MonitoringConfig;
import com.hospital.monitoring.agent.model.TomcatMetricDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.management.MBeanServerConnection;
import javax.management.ObjectName;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXConnectorFactory;
import javax.management.remote.JMXServiceURL;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;

/**
 * Tomcat metrics collector using JMX
 */
@Service
public class TomcatMetricsCollector {
    
    @Autowired
    private MonitoringConfig monitoringConfig;
    
    public TomcatMetricDto collectTomcatMetrics() {
        TomcatMetricDto dto = new TomcatMetricDto();
        
        try {
            dto.setHostName(InetAddress.getLocalHost().getHostName());
        } catch (UnknownHostException e) {
            dto.setHostName("unknown");
        }
        
        // If Tomcat monitoring is not enabled, return empty DTO
        if (!monitoringConfig.getTomcat().isEnabled()) {
            return null;
        }
        
        MBeanServerConnection connection = null;
        JMXConnector connector = null;
        
        try {
            // Connect to Tomcat JMX
            String jmxUrl = String.format("service:jmx:rmi:///jndi/rmi://%s:%d/jmxrmi",
                    monitoringConfig.getTomcat().getJmxHost(),
                    monitoringConfig.getTomcat().getJmxPort());
            
            JMXServiceURL url = new JMXServiceURL(jmxUrl);
            
            Map<String, Object> env = new HashMap<>();
            if (monitoringConfig.getTomcat().getUsername() != null && 
                monitoringConfig.getTomcat().getPassword() != null) {
                String[] credentials = {
                    monitoringConfig.getTomcat().getUsername(),
                    monitoringConfig.getTomcat().getPassword()
                };
                env.put(JMXConnector.CREDENTIALS, credentials);
            }
            
            connector = JMXConnectorFactory.connect(url, env);
            connection = connector.getMBeanServerConnection();
            
            // Collect JVM memory metrics
            collectJVMMetrics(connection, dto);
            
            // Collect Tomcat thread pool metrics
            collectThreadPoolMetrics(connection, dto);
            
            // Collect Tomcat global request processor metrics
            collectGlobalRequestProcessorMetrics(connection, dto);
            
        } catch (Exception e) {
            // Log error but don't throw - agent should continue running
            System.err.println("Failed to collect Tomcat metrics: " + e.getMessage());
            return null;
        } finally {
            if (connector != null) {
                try {
                    connector.close();
                } catch (Exception e) {
                    // Ignore close errors
                }
            }
        }
        
        return dto;
    }
    
    private void collectJVMMetrics(MBeanServerConnection connection, TomcatMetricDto dto) throws Exception {
        ObjectName memoryMBean = new ObjectName("java.lang:type=Memory");
        
        // Heap memory
        Long heapUsed = (Long) connection.getAttribute(memoryMBean, "HeapMemoryUsage.used");
        Long heapMax = (Long) connection.getAttribute(memoryMBean, "HeapMemoryUsage.max");
        dto.setHeapMemory(heapUsed != null ? heapUsed / (1024.0 * 1024.0) : 0.0);
        
        // Non-heap memory
        Long nonHeapUsed = (Long) connection.getAttribute(memoryMBean, "NonHeapMemoryUsage.used");
        dto.setNonHeapMemory(nonHeapUsed != null ? nonHeapUsed / (1024.0 * 1024.0) : 0.0);
        
        // Thread count
        ObjectName threadingMBean = new ObjectName("java.lang:type=Threading");
        Integer threadCount = (Integer) connection.getAttribute(threadingMBean, "ThreadCount");
        dto.setThreadCount(threadCount != null ? threadCount : 0);
    }
    
    private void collectThreadPoolMetrics(MBeanServerConnection connection, TomcatMetricDto dto) throws Exception {
        // Find Tomcat thread pool MBeans
        ObjectName threadPoolPattern = new ObjectName("Catalina:type=ThreadPool,*");
        var threadPools = connection.queryNames(threadPoolPattern, null);
        
        for (ObjectName threadPool : threadPools) {
            try {
                Integer currentThreadsBusy = (Integer) connection.getAttribute(threadPool, "currentThreadsBusy");
                if (currentThreadsBusy != null && currentThreadsBusy > 0) {
                    // This is likely the active thread pool
                    dto.setThreadCount(currentThreadsBusy);
                    break;
                }
            } catch (Exception e) {
                // Continue to next thread pool
            }
        }
    }
    
    private void collectGlobalRequestProcessorMetrics(MBeanServerConnection connection, TomcatMetricDto dto) throws Exception {
        // Find GlobalRequestProcessor MBeans
        ObjectName grpPattern = new ObjectName("Catalina:type=GlobalRequestProcessor,*");
        var grps = connection.queryNames(grpPattern, null);
        
        if (!grps.isEmpty()) {
            ObjectName grp = grps.iterator().next();
            try {
                Long requestCount = (Long) connection.getAttribute(grp, "requestCount");
                Long errorCount = (Long) connection.getAttribute(grp, "errorCount");
                Long processingTime = (Long) connection.getAttribute(grp, "processingTime");
                
                dto.setRequestCount(requestCount != null ? requestCount.intValue() : 0);
                dto.setErrorCount(errorCount != null ? errorCount.intValue() : 0);
                dto.setProcessingTime(processingTime != null ? processingTime.doubleValue() : 0.0);
            } catch (Exception e) {
                // Handle gracefully
            }
        }
        
        // Try to get session count from Manager MBeans
        ObjectName managerPattern = new ObjectName("Catalina:type=Manager,*");
        var managers = connection.queryNames(managerPattern, null);
        
        if (!managers.isEmpty()) {
            ObjectName manager = managers.iterator().next();
            try {
                Integer activeSessions = (Integer) connection.getAttribute(manager, "activeSessions");
                dto.setActiveSessions(activeSessions != null ? activeSessions : 0);
            } catch (Exception e) {
                // Handle gracefully
            }
        }
    }
}