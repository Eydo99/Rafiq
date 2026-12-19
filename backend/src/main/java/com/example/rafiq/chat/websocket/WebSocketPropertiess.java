package com.example.rafiq.chat.websocket;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "rafiq.chat.websocket")
public class WebSocketPropertiess {

    private String endpoint = "/ws/chat";
    private List<String> allowedOrigins = List.of("http://localhost:4200");
    private long heartbeatMs = 10_000L;
    private int messageSizeLimitBytes = 16 * 1024; // 16 KB
    private int sendTimeLimitMs = 10_000;
    private int sendBufferSizeLimitBytes = 512 * 1024; // 512 KB
}