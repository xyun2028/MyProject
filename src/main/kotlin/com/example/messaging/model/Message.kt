package com.example.messaging.model

import java.time.Instant
import java.util.*

data class Message(
    val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val destination: String,
    val payload: Any,
    val timestamp: Instant = Instant.now(),
    val origin: String? = null,
    val headers: Map<String, String> = emptyMap()
)

data class MessageEnvelope(
    val message: Message,
    val attempts: Int = 0,
    val lastAttempt: Instant? = null
)
