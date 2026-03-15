package com.hospital.monitoring.agent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hospital.monitoring.agent.config.AgentConfig;
import com.hospital.monitoring.agent.model.MetricsRequest;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

/**
 * Metrics sender to monitoring server
 */
@Service
public class MetricsSender {
    
    @Autowired
    private AgentConfig agentConfig;
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    private String authToken = null;
    
    public boolean sendMetrics(MetricsRequest request) {
        if (authToken == null) {
            System.err.println("Cannot send metrics: no authentication token");
            return false;
        }
        
        try (CloseableHttpClient httpClient = HttpClients.createDefault()) {
            String url = agentConfig.getServerUrl() + "/api/metrics/collect";
            
            HttpPost post = new HttpPost(url);
            post.setHeader("Authorization", "Bearer " + authToken);
            post.setHeader("Content-Type", "application/json");
            
            String json = objectMapper.writeValueAsString(request);
            post.setEntity(new StringEntity(json, ContentType.APPLICATION_JSON));
            
            var response = httpClient.execute(post);
            int statusCode = response.getCode();
            
            if (statusCode >= 200 && statusCode < 300) {
                System.out.println("Metrics sent successfully");
                return true;
            } else {
                System.err.println("Failed to send metrics: HTTP " + statusCode);
                return false;
            }
            
        } catch (Exception e) {
            System.err.println("Error sending metrics: " + e.getMessage());
            return false;
        }
    }
    
    public void setAuthToken(String token) {
        this.authToken = token;
        // Save token to file for persistence
        saveTokenToFile(token);
    }
    
    public String loadTokenFromFile() {
        try {
            Path tokenFile = Paths.get(".agent-token");
            if (Files.exists(tokenFile)) {
                String token = Files.readString(tokenFile).trim();
                if (!token.isEmpty()) {
                    this.authToken = token;
                    return token;
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to load token from file: " + e.getMessage());
        }
        return null;
    }
    
    private void saveTokenToFile(String token) {
        try {
            Path tokenFile = Paths.get(".agent-token");
            Files.write(tokenFile, token.getBytes(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            System.err.println("Failed to save token to file: " + e.getMessage());
        }
    }
}