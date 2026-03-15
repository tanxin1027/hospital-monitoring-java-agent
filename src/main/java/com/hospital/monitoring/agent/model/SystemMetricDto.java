package com.hospital.monitoring.agent.model;

import lombok.Data;

/**
 * System metrics DTO
 */
@Data
public class SystemMetricDto {
    
    private String hostName;
    private Double cpuUsage;
    private Double memoryUsage;
    private Double diskUsage;
    private Double networkIn;
    private Double networkOut;
    private Double loadAverage;
}