package com.example.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Main application entry point for the Real-Time Messaging Java demo.
 * 
 * <p>This application demonstrates:
 * <ul>
 *   <li>WebSocket-based real-time messaging in Java</li>
 *   <li>Redis-backed message persistence</li>
 *   <li>Custom message interceptors</li>
 *   <li>Async message processing</li>
 *   <li>REST API for programmatic message sending</li>
 * </ul>
 * 
 * @author Real-Time Messaging Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableAsync
public class Application {
    
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
