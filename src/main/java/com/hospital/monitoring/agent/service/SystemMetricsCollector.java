package com.hospital.monitoring.agent.service;

import com.hospital.monitoring.agent.model.SystemMetricDto;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/**
 * System metrics collector using OSHI library
 */
@Service
public class SystemMetricsCollector {
    
    private final SystemInfo systemInfo = new SystemInfo();
    private final HardwareAbstractionLayer hardware = systemInfo.getHardware();
    private final OperatingSystem os = systemInfo.getOperatingSystem();
    
    public SystemMetricDto collectSystemMetrics() {
        SystemMetricDto dto = new SystemMetricDto();
        
        try {
            dto.setHostName(InetAddress.getLocalHost().getHostName());
        } catch (UnknownHostException e) {
            dto.setHostName("unknown");
        }
        
        // CPU Usage
        CentralProcessor processor = hardware.getProcessor();
        double[] cpuLoad = processor.getSystemCpuLoadBetweenTicks();
        if (cpuLoad.length > 0) {
            dto.setCpuUsage(cpuLoad[0] * 100);
        }
        
        // Memory Usage
        GlobalMemory memory = hardware.getMemory();
        long totalMemory = memory.getTotal();
        long availableMemory = memory.getAvailable();
        double memoryUsage = (double) (totalMemory - availableMemory) / totalMemory * 100;
        dto.setMemoryUsage(memoryUsage);
        
        // Disk Usage
        OSFileStore[] fileStores = os.getFileSystem().getFileStores();
        if (fileStores.length > 0) {
            OSFileStore root = fileStores[0];
            long totalSpace = root.getTotalSpace();
            long usableSpace = root.getUsableSpace();
            double diskUsage = (double) (totalSpace - usableSpace) / totalSpace * 100;
            dto.setDiskUsage(diskUsage);
        }
        
        // Load Average (Unix-like systems)
        double[] loadAverage = os.getSystemLoadAverage(3);
        if (loadAverage[0] >= 0) {
            dto.setLoadAverage(loadAverage[0]);
        }
        
        // Network metrics would require additional implementation
        dto.setNetworkIn(0.0);
        dto.setNetworkOut(0.0);
        
        return dto;
    }
}