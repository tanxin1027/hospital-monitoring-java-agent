package com.hospital.monitoring.agent.model;

import lombok.Data;

/**
 * MySQL metrics DTO
 */
@Data
public class MysqlMetricDto {
    
    private String hostName;
    private String databaseName;
    private Integer connections;
    private Integer threadsConnected;
    private Integer threadsRunning;
    private Long questions;
    private Long slowQueries;
    private Integer uptime;
    private Double bufferPoolHitRate;
}