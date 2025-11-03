package com.example.messaging.lifecycle

import com.example.messaging.broker.RedisMessageBroker
import com.example.messaging.config.MessagingProperties
import com.example.messaging.websocket.WebSocketConnectionManager
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.annotation.PreDestroy

@Component
class GracefulShutdownHandler(
    private val webSocketConnectionManager: WebSocketConnectionManager,
    private val redisMessageBroker: RedisMessageBroker,
    private val messagingProperties: MessagingProperties
) : SmartLifecycle {
    
    private val logger = LoggerFactory.getLogger(javaClass)
    private var running = false
    private var executorService: ExecutorService? = null

    override fun start() {
        if (!running) {
            logger.info("Starting graceful shutdown handler")
            executorService = Executors.newFixedThreadPool(
                messagingProperties.executor.corePoolSize,
                { runnable ->
                    Thread(runnable, "${messagingProperties.executor.threadNamePrefix}${Thread.currentThread().id}")
                }
            )
            redisMessageBroker.start()
            running = true
            logger.info("Graceful shutdown handler started")
        }
    }

    override fun stop() {
        if (running) {
            logger.info("Initiating graceful shutdown")
            try {
                shutdownGracefully()
            } finally {
                running = false
            }
        }
    }

    override fun isRunning(): Boolean = running

    override fun getPhase(): Int = Integer.MAX_VALUE

    @PreDestroy
    fun shutdown() {
        logger.info("PreDestroy: Initiating graceful shutdown")
        shutdownGracefully()
    }

    private fun shutdownGracefully() {
        val startTime = System.currentTimeMillis()
        logger.info("Starting graceful shutdown sequence")

        try {
            logger.info("Step 1: Closing WebSocket connections")
            webSocketConnectionManager.shutdown()
            logger.info("WebSocket connections closed")

            logger.info("Step 2: Unsubscribing from Redis channels")
            redisMessageBroker.shutdown()
            logger.info("Redis subscriptions closed")

            logger.info("Step 3: Shutting down executor service")
            executorService?.let { executor ->
                executor.shutdown()
                try {
                    if (!executor.awaitTermination(
                            messagingProperties.executor.awaitTerminationSeconds.toLong(),
                            TimeUnit.SECONDS
                        )
                    ) {
                        logger.warn("Executor did not terminate gracefully, forcing shutdown")
                        val droppedTasks = executor.shutdownNow()
                        if (droppedTasks.isNotEmpty()) {
                            logger.error("Dropped ${droppedTasks.size} tasks during forced shutdown")
                        }
                        
                        if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                            logger.error("Executor did not terminate after forced shutdown")
                        }
                    } else {
                        logger.info("Executor service shut down successfully")
                    }
                } catch (e: InterruptedException) {
                    logger.error("Interrupted during executor shutdown", e)
                    executor.shutdownNow()
                    Thread.currentThread().interrupt()
                }
            }

            val duration = System.currentTimeMillis() - startTime
            logger.info("Graceful shutdown completed successfully in ${duration}ms")
        } catch (e: Exception) {
            logger.error("Error during graceful shutdown", e)
            throw e
        }
    }

    fun getExecutorService(): ExecutorService? = executorService
}
