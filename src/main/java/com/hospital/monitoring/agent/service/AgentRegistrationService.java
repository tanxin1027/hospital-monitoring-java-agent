package com.hospital.monitoring.agent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospital.monitoring.agent.config.AgentConfig;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.EntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/**
 * Agent registration service
 */
@Service
public class AgentRegistrationService {
    
    @Autowired
    private AgentConfig agentConfig;
    
    @Autowired
    private MetricsSender metricsSender;
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public String registerAgent() {
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            String url = agentConfig.getServerUrl() + "/api/agents/register";
            
            // Build registration request
            Map<String, Object> registrationData = new HashMap<>();
            registrationData.put("agentName", agentConfig.getName());
            
            // Get host info
            Map<String, Object> hostInfo = new HashMap<>();
            try {
                hostInfo.put("hostname", InetAddress.getLocalHost().getHostName());
                hostInfo.put("ip", InetAddress.getLocalHost().getHostAddress());
            } catch (Exception e) {
                hostInfo.put("hostname", "unknown");
                hostInfo.put("ip", "unknown");
            }
            hostInfo.put("os", System.getProperty("os.name"));
            hostInfo.put("javaVersion", System.getProperty("java.version"));
            
            registrationData.put("hostInfo", hostInfo);
            
            HttpPost post = new HttpPost(url);
            post.setHeader("Content-Type", "application/json");
            
            String json = objectMapper.writeValueAsString(registrationData);
            post.setEntity(EntityBuilder.create().setText(json).setContentType("application/json").build());
            
            var response = httpClient.execute(post);
            int statusCode = response.getCode();
            
            if (statusCode >= 200 && statusCode < 300) {
                String responseBody = response.getEntity().toString();
                JsonNode responseJson = objectMapper.readTree(responseBody);
                
                String token = responseJson.get("token").asText();
                if (token != null && !token.isEmpty()) {
                    metricsSender.setAuthToken(token);
                    System.out.println("Agent registered successfully with token: " + token.substring(0, 8) + "...");
                    return token;
                }
            }
            
            System.err.println("Failed to register agent: HTTP " + statusCode);
            return null;
            
        } catch (Exception e) {
            System.err.println("Error registering agent: " + e.getMessage());
            return null;
        }
    }
}