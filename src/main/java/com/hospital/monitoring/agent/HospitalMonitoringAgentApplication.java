package com.hospital.monitoring.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Hospital Monitoring Agent Application
 */
@SpringBootApplication
@EnableConfigurationProperties
public class HospitalMonitoringAgentApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(HospitalMonitoringAgentApplication.class, args);
    }
}