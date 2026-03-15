package com.hospital.monitoring.agent.model;

import lombok.Data;

/**
 * Tomcat metrics DTO
 */
@Data
public class TomcatMetricDto {
    
    private String hostName;
    private String contextPath;
    private Double heapMemory;
    private Double nonHeapMemory;
    private Integer threadCount;
    private Integer activeSessions;
    private Integer requestCount;
    private Integer errorCount;
    private Double processingTime;
}