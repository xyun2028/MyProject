package com.example.demo

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Main application entry point for the Real-Time Messaging demo.
 * 
 * This application demonstrates:
 * - WebSocket-based real-time messaging
 * - Redis-backed message persistence
 * - Custom authentication
 * - REST API for programmatic message sending
 */
@SpringBootApplication
class RealtimeMessagingDemoApplication

fun main(args: Array<String>) {
    runApplication<RealtimeMessagingDemoApplication>(*args)
}
