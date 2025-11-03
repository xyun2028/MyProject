package com.example.messaging.logging

import org.slf4j.MDC

object MdcContext {
    const val USER_ID = "userId"
    const val MESSAGE_ID = "messageId"
    const val ORIGIN = "origin"

    fun setUserId(userId: String?) {
        if (userId != null) {
            MDC.put(USER_ID, userId)
        } else {
            MDC.remove(USER_ID)
        }
    }

    fun setMessageId(messageId: String?) {
        if (messageId != null) {
            MDC.put(MESSAGE_ID, messageId)
        } else {
            MDC.remove(MESSAGE_ID)
        }
    }

    fun setOrigin(origin: String?) {
        if (origin != null) {
            MDC.put(ORIGIN, origin)
        } else {
            MDC.remove(ORIGIN)
        }
    }

    fun clear() {
        MDC.remove(USER_ID)
        MDC.remove(MESSAGE_ID)
        MDC.remove(ORIGIN)
    }

    fun <T> withContext(
        userId: String? = null,
        messageId: String? = null,
        origin: String? = null,
        block: () -> T
    ): T {
        try {
            setUserId(userId)
            setMessageId(messageId)
            setOrigin(origin)
            return block()
        } finally {
            clear()
        }
    }
}
