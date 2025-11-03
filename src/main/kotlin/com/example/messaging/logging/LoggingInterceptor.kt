package com.example.messaging.logging

import com.example.messaging.model.Message
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Aspect
@Component
class LoggingInterceptor {
    
    private val logger = LoggerFactory.getLogger(javaClass)

    @Around("execution(* com.example.messaging.service.MessageService.*(..)) && args(message,..)")
    fun logMessageOperation(joinPoint: ProceedingJoinPoint, message: Message): Any? {
        return MdcContext.withContext(
            userId = message.userId,
            messageId = message.id,
            origin = message.origin
        ) {
            val startTime = System.currentTimeMillis()
            try {
                logger.debug("Processing message operation: ${joinPoint.signature.name}")
                val result = joinPoint.proceed()
                val duration = System.currentTimeMillis() - startTime
                logger.info("Successfully processed message operation: ${joinPoint.signature.name} in ${duration}ms")
                result
            } catch (e: Exception) {
                val duration = System.currentTimeMillis() - startTime
                logger.error("Failed to process message operation: ${joinPoint.signature.name} after ${duration}ms", e)
                throw e
            }
        }
    }

    @Around("execution(* com.example.messaging.service.MessageService.sendToUser(..)) && args(userId,destination,payload,..)")
    fun logSendToUser(joinPoint: ProceedingJoinPoint, userId: String, destination: String, payload: Any): Any? {
        return MdcContext.withContext(userId = userId) {
            val startTime = System.currentTimeMillis()
            try {
                logger.debug("Sending message to user: $userId at destination: $destination")
                val result = joinPoint.proceed()
                val duration = System.currentTimeMillis() - startTime
                logger.info("Successfully sent message to user: $userId in ${duration}ms")
                result
            } catch (e: Exception) {
                val duration = System.currentTimeMillis() - startTime
                logger.error("Failed to send message to user: $userId after ${duration}ms", e)
                throw e
            }
        }
    }
}
