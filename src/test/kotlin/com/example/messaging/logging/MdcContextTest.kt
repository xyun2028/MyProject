package com.example.messaging.logging

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.slf4j.MDC

class MdcContextTest {

    @AfterEach
    fun cleanup() {
        MDC.clear()
    }

    @Test
    fun `should set and get userId`() {
        MdcContext.setUserId("user123")
        assertEquals("user123", MDC.get(MdcContext.USER_ID))
    }

    @Test
    fun `should set and get messageId`() {
        MdcContext.setMessageId("msg456")
        assertEquals("msg456", MDC.get(MdcContext.MESSAGE_ID))
    }

    @Test
    fun `should set and get origin`() {
        MdcContext.setOrigin("web-app")
        assertEquals("web-app", MDC.get(MdcContext.ORIGIN))
    }

    @Test
    fun `should remove userId when null`() {
        MdcContext.setUserId("user123")
        assertEquals("user123", MDC.get(MdcContext.USER_ID))
        
        MdcContext.setUserId(null)
        assertNull(MDC.get(MdcContext.USER_ID))
    }

    @Test
    fun `should remove messageId when null`() {
        MdcContext.setMessageId("msg456")
        assertEquals("msg456", MDC.get(MdcContext.MESSAGE_ID))
        
        MdcContext.setMessageId(null)
        assertNull(MDC.get(MdcContext.MESSAGE_ID))
    }

    @Test
    fun `should remove origin when null`() {
        MdcContext.setOrigin("web-app")
        assertEquals("web-app", MDC.get(MdcContext.ORIGIN))
        
        MdcContext.setOrigin(null)
        assertNull(MDC.get(MdcContext.ORIGIN))
    }

    @Test
    fun `should clear all MDC values`() {
        MdcContext.setUserId("user123")
        MdcContext.setMessageId("msg456")
        MdcContext.setOrigin("web-app")
        
        MdcContext.clear()
        
        assertNull(MDC.get(MdcContext.USER_ID))
        assertNull(MDC.get(MdcContext.MESSAGE_ID))
        assertNull(MDC.get(MdcContext.ORIGIN))
    }

    @Test
    fun `should execute block with context and clear afterwards`() {
        val result = MdcContext.withContext(
            userId = "user123",
            messageId = "msg456",
            origin = "web-app"
        ) {
            assertEquals("user123", MDC.get(MdcContext.USER_ID))
            assertEquals("msg456", MDC.get(MdcContext.MESSAGE_ID))
            assertEquals("web-app", MDC.get(MdcContext.ORIGIN))
            "success"
        }
        
        assertEquals("success", result)
        assertNull(MDC.get(MdcContext.USER_ID))
        assertNull(MDC.get(MdcContext.MESSAGE_ID))
        assertNull(MDC.get(MdcContext.ORIGIN))
    }

    @Test
    fun `should clear context even when exception is thrown`() {
        assertThrows(RuntimeException::class.java) {
            MdcContext.withContext(
                userId = "user123",
                messageId = "msg456",
                origin = "web-app"
            ) {
                throw RuntimeException("Test exception")
            }
        }
        
        assertNull(MDC.get(MdcContext.USER_ID))
        assertNull(MDC.get(MdcContext.MESSAGE_ID))
        assertNull(MDC.get(MdcContext.ORIGIN))
    }

    @Test
    fun `should support partial context`() {
        MdcContext.withContext(userId = "user123") {
            assertEquals("user123", MDC.get(MdcContext.USER_ID))
            assertNull(MDC.get(MdcContext.MESSAGE_ID))
            assertNull(MDC.get(MdcContext.ORIGIN))
        }
    }

    @Test
    fun `should support nested contexts`() {
        MdcContext.withContext(userId = "user1") {
            assertEquals("user1", MDC.get(MdcContext.USER_ID))
            
            MdcContext.withContext(userId = "user2", messageId = "msg1") {
                assertEquals("user2", MDC.get(MdcContext.USER_ID))
                assertEquals("msg1", MDC.get(MdcContext.MESSAGE_ID))
            }
            
            assertNull(MDC.get(MdcContext.USER_ID))
            assertNull(MDC.get(MdcContext.MESSAGE_ID))
        }
    }
}
