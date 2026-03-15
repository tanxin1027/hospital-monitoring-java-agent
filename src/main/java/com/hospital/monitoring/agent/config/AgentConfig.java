package com.hospital.monitoring.agent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Agent configuration properties
 */
@Data
@Component
@ConfigurationProperties(prefix = "agent")
public class AgentConfig {
    
    private String name;
    private String serverUrl;
    private long registrationInterval;
    private long collectionInterval;
    private long heartbeatInterval;
}