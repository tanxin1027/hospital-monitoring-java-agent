package com.hospital.monitoring.agent.model;

import lombok.Data;
import java.util.List;

/**
 * Metrics request DTO for sending to monitoring server
 */
@Data
public class MetricsRequest {
    
    private List<SystemMetricDto> systemMetrics;
    private List<TomcatMetricDto> tomcatMetrics;
    private List<MysqlMetricDto> mysqlMetrics;
}