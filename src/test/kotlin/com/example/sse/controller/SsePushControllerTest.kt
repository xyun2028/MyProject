package com.example.sse.controller

import com.example.sse.properties.SsePushProperties
import com.example.sse.service.SseConnectionManager
import io.mockk.*
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SsePushControllerTest {
    
    private lateinit var connectionManager: SseConnectionManager
    private lateinit var properties: SsePushProperties
    private lateinit var controller: SsePushController
    
    @BeforeEach
    fun setup() {
        connectionManager = mockk()
        properties = SsePushProperties(
            endpoint = SsePushProperties.EndpointConfig(
                path = "/sse/events"
            ),
            timeout = SsePushProperties.TimeoutConfig(
                connection = Duration.ofMinutes(30)
            ),
            jwt = SsePushProperties.JwtConfig(
                enabled = false
            )
        )
        controller = SsePushController(connectionManager, properties)
    }
    
    @Test
    fun `should create SSE connection with generated id`() {
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.parameterMap } returns emptyMap()
        every { connectionManager.register(any(), any(), any()) } returns true
        
        val emitter = controller.connect(null, request)
        
        assertNotNull(emitter)
        verify { connectionManager.register(match { it.startsWith("sse-") }, any(), any()) }
    }
    
    @Test
    fun `should create SSE connection with provided id`() {
        val connectionId = "custom-connection-id"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.parameterMap } returns emptyMap()
        every { connectionManager.register(connectionId, any(), any()) } returns true
        
        val emitter = controller.connect(connectionId, request)
        
        assertNotNull(emitter)
        verify { connectionManager.register(connectionId, any(), any()) }
    }
    
    @Test
    fun `should extract metadata from request`() {
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "192.168.1.100"
        every { request.remoteHost } returns "client.example.com"
        every { request.getHeader("User-Agent") } returns "Mozilla/5.0"
        every { request.parameterMap } returns mapOf(
            "userId" to arrayOf("12345"),
            "tenant" to arrayOf("acme-corp")
        )
        
        var capturedMetadata: Map<String, Any>? = null
        every { connectionManager.register(any(), any(), capture(slot<Map<String, Any>>().also { capturedMetadata = it.captured })) } returns true
        
        controller.connect(connectionId, request)
        
        verify { 
            connectionManager.register(
                connectionId, 
                any(), 
                match { metadata ->
                    "192.168.1.100".equals(metadata["remoteAddr"]) &&
                    "client.example.com".equals(metadata["remoteHost"]) &&
                    "Mozilla/5.0".equals(metadata["userAgent"])
                }
            ) 
        }
    }
    
    @Test
    fun `should send initial connected event`() {
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.parameterMap } returns emptyMap()
        
        val emitterSlot = slot<SseEmitter>()
        every { connectionManager.register(connectionId, capture(emitterSlot), any()) } returns true
        
        controller.connect(connectionId, request)
        
        verify { connectionManager.register(connectionId, any(), any()) }
    }
    
    @Test
    fun `should handle registration failure`() {
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.parameterMap } returns emptyMap()
        every { connectionManager.register(connectionId, any(), any()) } returns false
        
        val emitter = controller.connect(connectionId, request)
        
        assertNotNull(emitter)
    }
    
    @Test
    fun `should extract JWT from header when enabled`() {
        val propertiesWithJwt = properties.copy(
            jwt = SsePushProperties.JwtConfig(
                enabled = true,
                extractionStrategy = "header",
                headerName = "Authorization"
            )
        )
        val controllerWithJwt = SsePushController(connectionManager, propertiesWithJwt)
        
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.getHeader("Authorization") } returns "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"
        every { request.parameterMap } returns emptyMap()
        
        every { connectionManager.register(any(), any(), any()) } returns true
        
        controllerWithJwt.connect(connectionId, request)
        
        verify { 
            connectionManager.register(
                connectionId, 
                any(), 
                match { metadata ->
                    val jwtData = metadata["jwt"] as? Map<*, *>
                    jwtData != null && "header".equals(jwtData["extractedFrom"])
                }
            ) 
        }
    }
    
    @Test
    fun `should extract JWT from query parameter when enabled`() {
        val propertiesWithJwt = properties.copy(
            jwt = SsePushProperties.JwtConfig(
                enabled = true,
                extractionStrategy = "query",
                queryParamName = "token"
            )
        )
        val controllerWithJwt = SsePushController(connectionManager, propertiesWithJwt)
        
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.getParameter("token") } returns "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"
        every { request.parameterMap } returns mapOf(
            "token" to arrayOf("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9")
        )
        
        every { connectionManager.register(any(), any(), any()) } returns true
        
        controllerWithJwt.connect(connectionId, request)
        
        verify { 
            connectionManager.register(
                connectionId, 
                any(), 
                match { metadata ->
                    val jwtData = metadata["jwt"] as? Map<*, *>
                    jwtData != null && "query".equals(jwtData["extractedFrom"])
                }
            ) 
        }
    }
    
    @Test
    fun `should extract JWT from cookie when enabled`() {
        val propertiesWithJwt = properties.copy(
            jwt = SsePushProperties.JwtConfig(
                enabled = true,
                extractionStrategy = "cookie",
                cookieName = "jwt_token"
            )
        )
        val controllerWithJwt = SsePushController(connectionManager, propertiesWithJwt)
        
        val connectionId = "test-1"
        val request = mockk<HttpServletRequest>(relaxed = true)
        val cookie = Cookie("jwt_token", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9")
        every { request.remoteAddr } returns "127.0.0.1"
        every { request.remoteHost } returns "localhost"
        every { request.getHeader("User-Agent") } returns "test-agent"
        every { request.cookies } returns arrayOf(cookie)
        every { request.parameterMap } returns emptyMap()
        
        every { connectionManager.register(any(), any(), any()) } returns true
        
        controllerWithJwt.connect(connectionId, request)
        
        verify { 
            connectionManager.register(
                connectionId, 
                any(), 
                match { metadata ->
                    val jwtData = metadata["jwt"] as? Map<*, *>
                    jwtData != null && "cookie".equals(jwtData["extractedFrom"])
                }
            ) 
        }
    }
}
