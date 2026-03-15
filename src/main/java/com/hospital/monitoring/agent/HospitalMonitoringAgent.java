package com.hospital.monitoring.agent;

import com.hospital.monitoring.agent.dto.AgentRegistrationRequest;
import com.hospital.monitoring.agent.dto.AgentRegistrationResponse;
import com.hospital.monitoring.agent.dto.MetricsRequest;
import com.hospital.monitoring.agent.dto.SystemMetricDto;
import com.hospital.monitoring.agent.dto.TomcatMetricDto;
import com.hospital.monitoring.agent.dto.MysqlMetricDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Hospital Monitoring Agent - Java implementation for intranet monitoring
 * Collects system, Tomcat, and MySQL metrics and sends to central server
 */
public class HospitalMonitoringAgent {
    
    private static final Logger logger = LoggerFactory.getLogger(HospitalMonitoringAgent.class);
    
    private final String serverUrl;
    private final String agentName;
    private final long collectionInterval;
    private final boolean enableTomcat;
    private final boolean enableMysql;
    
    private String authToken;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final ScheduledExecutorService scheduler;
    
    public HospitalMonitoringAgent() {
        // Load configuration from environment variables or system properties
        this.serverUrl = System.getProperty("server.url", 
            System.getenv().getOrDefault("SERVER_URL", "http://localhost:8080"));
        this.agentName = System.getProperty("agent.name", 
            System.getenv().getOrDefault("AGENT_NAME", "hospital-agent-" + getHostName()));
        this.collectionInterval = Long.parseLong(System.getProperty("collection.interval", 
            System.getenv().getOrDefault("COLLECTION_INTERVAL", "60000")));
        this.enableTomcat = Boolean.parseBoolean(System.getProperty("enable.tomcat", 
            System.getenv().getOrDefault("ENABLE_TOMCAT", "false")));
        this.enableMysql = Boolean.parseBoolean(System.getProperty("enable.mysql", 
            System.getenv().getOrDefault("ENABLE_MYSQL", "false")));
        
        this.objectMapper = new ObjectMapper();
        this.httpClient = new HttpClient(serverUrl);
        this.scheduler = Executors.newScheduledThreadPool(1);
    }
    
    private String getHostName() {
        try {
            return java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            logger.warn("Failed to get hostname", e);
            return "unknown-host";
        }
    }
    
    public void start() {
        logger.info("Starting Hospital Monitoring Agent");
        logger.info("Server URL: {}", serverUrl);
        logger.info("Agent Name: {}", agentName);
        logger.info("Collection Interval: {} ms", collectionInterval);
        logger.info("Tomcat Monitoring: {}", enableTomcat);
        logger.info("MySQL Monitoring: {}", enableMysql);
        
        // Load existing token or register new agent
        if (!loadAuthToken()) {
            registerAgent();
        }
        
        if (authToken == null) {
            logger.error("Failed to obtain authentication token, exiting...");
            System.exit(1);
        }
        
        // Start metrics collection
        scheduler.scheduleAtFixedRate(this::collectAndSendMetrics, 0, collectionInterval, TimeUnit.MILLISECONDS);
        
        // Add shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutting down agent gracefully...");
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
            logger.info("Agent shutdown complete");
        }));
        
        logger.info("Agent started successfully!");
    }
    
    private boolean loadAuthToken() {
        File tokenFile = new File(".agent-token");
        if (tokenFile.exists()) {
            try {
                String token = Files.readString(tokenFile.toPath()).trim();
                if (!token.isEmpty()) {
                    authToken = token;
                    logger.info("Loaded existing authentication token");
                    return true;
                }
            } catch (IOException e) {
                logger.warn("Failed to load token file", e);
            }
        }
        return false;
    }
    
    private void saveAuthToken(String token) {
        try {
            Files.writeString(new File(".agent-token").toPath(), token);
            this.authToken = token;
            logger.info("Saved authentication token");
        } catch (IOException e) {
            logger.error("Failed to save token file", e);
        }
    }
    
    private void registerAgent() {
        try {
            AgentRegistrationRequest request = new AgentRegistrationRequest();
            request.setAgentName(agentName);
            request.setHostInfo(getHostInfo());
            
            AgentRegistrationResponse response = httpClient.registerAgent(request);
            if (response != null && response.getToken() != null) {
                saveAuthToken(response.getToken());
                logger.info("Agent registered successfully: {}", response.getMessage());
            } else {
                logger.error("Agent registration failed");
            }
        } catch (Exception e) {
            logger.error("Failed to register agent", e);
        }
    }
    
    private String getHostInfo() {
        Map<String, Object> hostInfo = new HashMap<>();
        hostInfo.put("hostname", getHostName());
        hostInfo.put("os", System.getProperty("os.name"));
        hostInfo.put("osVersion", System.getProperty("os.version"));
        hostInfo.put("architecture", System.getProperty("os.arch"));
        hostInfo.put("javaVersion", System.getProperty("java.version"));
        hostInfo.put("totalMemory", Runtime.getRuntime().totalMemory());
        hostInfo.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        
        try {
            return objectMapper.writeValueAsString(hostInfo);
        } catch (Exception e) {
            logger.warn("Failed to serialize host info", e);
            return "{}";
        }
    }
    
    private void collectAndSendMetrics() {
        try {
            MetricsRequest metricsRequest = new MetricsRequest();
            
            // Collect system metrics
            List<SystemMetricDto> systemMetrics = collectSystemMetrics();
            metricsRequest.setSystemMetrics(systemMetrics);
            
            // Collect Tomcat metrics if enabled
            if (enableTomcat) {
                List<TomcatMetricDto> tomcatMetrics = collectTomcatMetrics();
                metricsRequest.setTomcatMetrics(tomcatMetrics);
            }
            
            // Collect MySQL metrics if enabled
            if (enableMysql) {
                List<MysqlMetricDto> mysqlMetrics = collectMysqlMetrics();
                metricsRequest.setMysqlMetrics(mysqlMetrics);
            }
            
            // Send metrics to server
            boolean success = httpClient.sendMetrics(authToken, metricsRequest);
            if (success) {
                logger.info("Successfully sent {} metrics to server", 
                    systemMetrics.size() + 
                    (enableTomcat ? 1 : 0) + 
                    (enableMysql ? 1 : 0));
            } else {
                logger.warn("Failed to send metrics to server");
            }
            
        } catch (Exception e) {
            logger.error("Error collecting or sending metrics", e);
        }
    }
    
    private List<SystemMetricDto> collectSystemMetrics() {
        SystemMetricDto metric = new SystemMetricDto();
        metric.setHostName(getHostName());
        
        // CPU Usage (approximation)
        double cpuUsage = getCpuUsage();
        metric.setCpuUsage(cpuUsage);
        
        // Memory Usage
        double memoryUsage = getMemoryUsage();
        metric.setMemoryUsage(memoryUsage);
        
        // Disk Usage
        double diskUsage = getDiskUsage();
        metric.setDiskUsage(diskUsage);
        
        // Network stats (placeholder - would need additional implementation)
        metric.setNetworkIn(0.0);
        metric.setNetworkOut(0.0);
        
        // Load Average (Unix-like systems)
        double loadAverage = getLoadAverage();
        metric.setLoadAverage(loadAverage);
        
        return Collections.singletonList(metric);
    }
    
    private double getCpuUsage() {
        // Simple CPU usage approximation using JMX
        try {
            com.sun.management.OperatingSystemMXBean osBean = 
                (com.sun.management.OperatingSystemMXBean) 
                java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            return osBean.getProcessCpuLoad() * 100;
        } catch (Exception e) {
            logger.warn("Failed to get CPU usage via JMX", e);
            // Fallback: use system command on Unix-like systems
            if (!System.getProperty("os.name").toLowerCase().contains("windows")) {
                try {
                    Process process = Runtime.getRuntime().exec("top -bn1 | grep 'Cpu(s)'");
                    java.io.BufferedReader reader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(process.getInputStream()));
                    String line = reader.readLine();
                    if (line != null) {
                        // Parse: %Cpu(s):  2.3 us,  0.7 sy,  0.0 ni, 96.7 id,  0.3 wa,  0.0 hi,  0.0 si,  0.0 st
                        String[] parts = line.split(",");
                        if (parts.length >= 4) {
                            String idleStr = parts[3].trim().split(" ")[0];
                            double idle = Double.parseDouble(idleStr);
                            return 100.0 - idle;
                        }
                    }
                } catch (Exception ex) {
                    logger.warn("Failed to get CPU usage via system command", ex);
                }
            }
        }
        return 0.0;
    }
    
    private double getMemoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        return (double) usedMemory / totalMemory * 100;
    }
    
    private double getDiskUsage() {
        try {
            File root = new File("/");
            long totalSpace = root.getTotalSpace();
            long freeSpace = root.getFreeSpace();
            long usedSpace = totalSpace - freeSpace;
            return (double) usedSpace / totalSpace * 100;
        } catch (Exception e) {
            logger.warn("Failed to get disk usage", e);
            return 0.0;
        }
    }
    
    private double getLoadAverage() {
        double[] loadAverage = java.lang.management.ManagementFactory
            .getOperatingSystemMXBean().getSystemLoadAverage();
        if (loadAverage[0] >= 0) {
            return loadAverage[0];
        }
        return 0.0;
    }
    
    private List<TomcatMetricDto> collectTomcatMetrics() {
        TomcatMetricDto metric = new TomcatMetricDto();
        metric.setHostName(getHostName());
        metric.setContextPath("/"); // Default context
        
        try {
            // Get JVM memory usage
            java.lang.management.MemoryMXBean memoryBean = 
                java.lang.management.ManagementFactory.getMemoryMXBean();
            long heapMemory = memoryBean.getHeapMemoryUsage().getUsed() / (1024 * 1024); // MB
            long nonHeapMemory = memoryBean.getNonHeapMemoryUsage().getUsed() / (1024 * 1024); // MB
            
            metric.setHeapMemory((double) heapMemory);
            metric.setNonHeapMemory((double) nonHeapMemory);
            
            // Get thread count
            java.lang.management.ThreadMXBean threadBean = 
                java.lang.management.ManagementFactory.getThreadMXBean();
            metric.setThreadCount((int) threadBean.getThreadCount());
            
            // These would typically come from Tomcat's JMX or manager API
            // For now, using simulated/random values
            metric.setActiveSessions((int) (Math.random() * 100));
            metric.setRequestCount((int) (Math.random() * 1000));
            metric.setErrorCount((int) (Math.random() * 10));
            metric.setProcessingTime(Math.random() * 100);
            
        } catch (Exception e) {
            logger.warn("Failed to collect Tomcat metrics", e);
            // Set default values
            metric.setHeapMemory(0.0);
            metric.setNonHeapMemory(0.0);
            metric.setThreadCount(0);
            metric.setActiveSessions(0);
            metric.setRequestCount(0);
            metric.setErrorCount(0);
            metric.setProcessingTime(0.0);
        }
        
        return Collections.singletonList(metric);
    }
    
    private List<MysqlMetricDto> collectMysqlMetrics() {
        MysqlMetricDto metric = new MysqlMetricDto();
        metric.setHostName(getHostName());
        metric.setDatabaseName("hospital_db"); // Default database name
        
        // In a real implementation, you would connect to MySQL and run:
        // SHOW STATUS LIKE 'Threads_connected';
        // SHOW STATUS LIKE 'Connections';
        // SHOW STATUS LIKE 'Questions';
        // SHOW STATUS LIKE 'Slow_queries';
        // SHOW VARIABLES LIKE 'uptime';
        // And calculate buffer pool hit rate from InnoDB metrics
        
        // For now, using simulated values
        try {
            metric.setConnections((int) (Math.random() * 100));
            metric.setThreadsConnected((int) (Math.random() * 50));
            metric.setThreadsRunning((int) (Math.random() * 20));
            metric.setQuestions((long) (Math.random() * 10000));
            metric.setSlowQueries((long) (Math.random() * 5));
            metric.setUptime((int) (System.currentTimeMillis() / 1000)); // Approximate uptime
            metric.setBufferPoolHitRate(Math.random() * 100); // Percentage
        } catch (Exception e) {
            logger.warn("Failed to collect MySQL metrics", e);
            // Set default values
            metric.setConnections(0);
            metric.setThreadsConnected(0);
            metric.setThreadsRunning(0);
            metric.setQuestions(0L);
            metric.setSlowQueries(0L);
            metric.setUptime(0);
            metric.setBufferPoolHitRate(0.0);
        }
        
        return Collections.singletonList(metric);
    }
    
    public static void main(String[] args) {
        new HospitalMonitoringAgent().start();
    }
}