# MessageSerializer

Extension point for customizing message serialization format.

## Package

`com.example.messaging.serialization`

## Description

`MessageSerializer` provides an extension point for customizing how messages are serialized for WebSocket transmission. The library includes default implementations for JSON, Protocol Buffers, and MessagePack, but you can implement custom serialization for any format.

## Interface Definition

```kotlin
package com.example.messaging.serialization

import kotlin.reflect.KClass

/**
 * Serializer for message payloads.
 * 
 * Implement this interface to provide custom serialization logic for
 * messages sent through the real-time messaging system. The serializer
 * is responsible for converting message payloads to bytes for transmission
 * and parsing bytes back to objects on receipt.
 * 
 * The messaging system will automatically use the configured serializer
 * for all message operations.
 * 
 * Implementations should be thread-safe as they may be called concurrently
 * from multiple threads.
 * 
 * @see JsonMessageSerializer
 * @see ProtobufMessageSerializer
 * @see MessagePackSerializer
 */
interface MessageSerializer {
    
    /**
     * Serialize a message payload to bytes.
     * 
     * This method is called before sending a message over WebSocket.
     * The implementation should convert the payload object to a byte array
     * that can be transmitted and later deserialized.
     * 
     * @param payload The message payload to serialize
     * @return Serialized byte array
     * @throws MessageSerializationException if serialization fails
     * 
     * @sample serializeExample
     */
    fun serialize(payload: Any): ByteArray
    
    /**
     * Deserialize bytes to a message payload.
     * 
     * This method is called when receiving a message over WebSocket.
     * The implementation should parse the byte array and reconstruct
     * the original object of the specified type.
     * 
     * @param data The serialized byte array
     * @param targetType The expected type of the deserialized object
     * @return Deserialized object
     * @throws MessageSerializationException if deserialization fails
     * 
     * @sample deserializeExample
     */
    fun deserialize(data: ByteArray, targetType: Class<*>): Any
    
    /**
     * Check if this serializer supports a specific type.
     * 
     * This method is called to determine if the serializer can handle
     * a given payload type. Useful when multiple serializers are registered
     * and type-based routing is needed.
     * 
     * @param type The type to check
     * @return true if this serializer can handle the type
     */
    fun supportsType(type: Class<*>): Boolean = true
    
    /**
     * Get the content type identifier for this serialization format.
     * 
     * Used for content negotiation and debugging.
     * 
     * @return Content type string (e.g., "application/json", "application/protobuf")
     */
    fun getContentType(): String
    
    /**
     * Optional: Serialize to string representation.
     * 
     * Useful for text-based protocols or debugging.
     * Default implementation converts bytes to Base64.
     * 
     * @param payload The message payload
     * @return String representation
     */
    fun serializeToString(payload: Any): String {
        val bytes = serialize(payload)
        return java.util.Base64.getEncoder().encodeToString(bytes)
    }
}

/**
 * Exception thrown when serialization or deserialization fails.
 */
class MessageSerializationException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
```

## Built-in Implementations

### JSON Serializer (Default)

```kotlin
package com.example.messaging.serialization

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.stereotype.Component

/**
 * JSON-based message serializer using Jackson.
 * 
 * This is the default serializer used by the messaging system.
 * It provides good compatibility and human-readable format.
 */
@Component
class JsonMessageSerializer(
    private val objectMapper: ObjectMapper = jacksonObjectMapper()
) : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        return try {
            objectMapper.writeValueAsBytes(payload)
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to serialize payload to JSON",
                e
            )
        }
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        return try {
            objectMapper.readValue(data, targetType)
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to deserialize JSON to ${targetType.name}",
                e
            )
        }
    }
    
    override fun getContentType(): String = "application/json"
}
```

## Custom Implementation Examples

### Protocol Buffers Serializer

```kotlin
import com.google.protobuf.Message
import com.google.protobuf.Parser
import org.springframework.stereotype.Component

/**
 * Protocol Buffers message serializer.
 * 
 * Provides efficient binary serialization using Protocol Buffers.
 * Requires message types to implement com.google.protobuf.Message.
 */
@Component
class ProtobufMessageSerializer : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        if (payload !is Message) {
            throw MessageSerializationException(
                "Payload must be a Protocol Buffer Message, got: ${payload::class.java}"
            )
        }
        
        return try {
            payload.toByteArray()
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to serialize Protocol Buffer message",
                e
            )
        }
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        if (!Message::class.java.isAssignableFrom(targetType)) {
            throw MessageSerializationException(
                "Target type must be a Protocol Buffer Message: $targetType"
            )
        }
        
        return try {
            // Get the parser for this message type
            val parserMethod = targetType.getMethod("parser")
            val parser = parserMethod.invoke(null) as Parser<*>
            parser.parseFrom(data)
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to deserialize Protocol Buffer message",
                e
            )
        }
    }
    
    override fun supportsType(type: Class<*>): Boolean {
        return Message::class.java.isAssignableFrom(type)
    }
    
    override fun getContentType(): String = "application/x-protobuf"
}
```

### Compressed JSON Serializer

```kotlin
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.springframework.stereotype.Component

/**
 * Compressed JSON serializer using GZIP.
 * 
 * Wraps the standard JSON serializer with GZIP compression
 * to reduce message size for large payloads.
 */
@Component
class CompressedJsonSerializer(
    private val delegate: JsonMessageSerializer = JsonMessageSerializer()
) : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        val jsonBytes = delegate.serialize(payload)
        
        return ByteArrayOutputStream().use { byteStream ->
            GZIPOutputStream(byteStream).use { gzipStream ->
                gzipStream.write(jsonBytes)
            }
            byteStream.toByteArray()
        }
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        val decompressed = data.inputStream().use { byteStream ->
            GZIPInputStream(byteStream).use { gzipStream ->
                gzipStream.readBytes()
            }
        }
        
        return delegate.deserialize(decompressed, targetType)
    }
    
    override fun getContentType(): String = "application/json+gzip"
}
```

### Avro Serializer

```kotlin
import org.apache.avro.Schema
import org.apache.avro.generic.GenericDatumReader
import org.apache.avro.generic.GenericDatumWriter
import org.apache.avro.generic.GenericRecord
import org.apache.avro.io.DecoderFactory
import org.apache.avro.io.EncoderFactory
import java.io.ByteArrayOutputStream

/**
 * Apache Avro message serializer.
 * 
 * Provides schema-based serialization with Avro.
 */
@Component
class AvroMessageSerializer(
    private val schemaRegistry: SchemaRegistry
) : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        if (payload !is GenericRecord) {
            throw MessageSerializationException(
                "Payload must be an Avro GenericRecord"
            )
        }
        
        return try {
            val schema = payload.schema
            val writer = GenericDatumWriter<GenericRecord>(schema)
            
            ByteArrayOutputStream().use { outputStream ->
                val encoder = EncoderFactory.get()
                    .binaryEncoder(outputStream, null)
                writer.write(payload, encoder)
                encoder.flush()
                outputStream.toByteArray()
            }
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to serialize Avro message",
                e
            )
        }
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        return try {
            // Get schema from registry based on type
            val schema = schemaRegistry.getSchema(targetType)
            val reader = GenericDatumReader<GenericRecord>(schema)
            
            val decoder = DecoderFactory.get()
                .binaryDecoder(data, null)
            reader.read(null, decoder)
        } catch (e: Exception) {
            throw MessageSerializationException(
                "Failed to deserialize Avro message",
                e
            )
        }
    }
    
    override fun supportsType(type: Class<*>): Boolean {
        return schemaRegistry.hasSchema(type)
    }
    
    override fun getContentType(): String = "application/avro"
}
```

### Encryption Wrapper

```kotlin
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import org.springframework.stereotype.Component

/**
 * Encrypting serializer wrapper.
 * 
 * Wraps another serializer and adds AES encryption for secure messaging.
 */
@Component
class EncryptingSerializer(
    private val delegate: MessageSerializer,
    private val encryptionKey: ByteArray
) : MessageSerializer {
    
    private val keySpec = SecretKeySpec(encryptionKey, "AES")
    
    override fun serialize(payload: Any): ByteArray {
        // Serialize with delegate
        val plainBytes = delegate.serialize(payload)
        
        // Encrypt
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        
        val encrypted = cipher.doFinal(plainBytes)
        val iv = cipher.iv
        
        // Prepend IV to encrypted data
        return iv + encrypted
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        // Extract IV
        val iv = data.copyOfRange(0, 16)
        val encrypted = data.copyOfRange(16, data.size)
        
        // Decrypt
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, javax.crypto.spec.IvParameterSpec(iv))
        val plainBytes = cipher.doFinal(encrypted)
        
        // Deserialize with delegate
        return delegate.deserialize(plainBytes, targetType)
    }
    
    override fun supportsType(type: Class<*>): Boolean {
        return delegate.supportsType(type)
    }
    
    override fun getContentType(): String {
        return "${delegate.getContentType()}+encrypted"
    }
}
```

## Configuration

### Using Custom Serializer

```kotlin
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

@Configuration
class SerializationConfig {
    
    /**
     * Use Protocol Buffers as the default serializer.
     */
    @Bean
    @Primary
    fun messageSerializer(): MessageSerializer {
        return ProtobufMessageSerializer()
    }
    
    /**
     * Or use compressed JSON for better performance.
     */
    // @Bean
    // @Primary
    // fun messageSerializer(): MessageSerializer {
    //     return CompressedJsonSerializer()
    // }
}
```

### Type-Based Routing

```kotlin
/**
 * Composite serializer that routes based on type.
 */
@Component
class CompositeMessageSerializer(
    private val serializers: List<MessageSerializer>
) : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        val serializer = serializers.firstOrNull { 
            it.supportsType(payload::class.java) 
        } ?: throw MessageSerializationException(
            "No serializer found for type: ${payload::class.java}"
        )
        
        return serializer.serialize(payload)
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        val serializer = serializers.firstOrNull { 
            it.supportsType(targetType) 
        } ?: throw MessageSerializationException(
            "No serializer found for type: $targetType"
        )
        
        return serializer.deserialize(data, targetType)
    }
    
    override fun getContentType(): String = "application/octet-stream"
}
```

## Best Practices

1. **Performance**
   - Reuse serializer instances (they should be stateless)
   - Consider binary formats for large messages
   - Use compression for text-based formats
   - Profile serialization overhead

2. **Compatibility**
   - Document schema changes
   - Support backward compatibility
   - Version your message formats
   - Test cross-version compatibility

3. **Security**
   - Validate deserialized objects
   - Prevent deserialization attacks
   - Use encryption for sensitive data
   - Implement size limits

4. **Error Handling**
   - Provide clear error messages
   - Log serialization failures
   - Include type information in errors
   - Handle malformed data gracefully

## See Also

- [MessageService](./MessageService.md) - For using the configured serializer
- [Configuration Reference](../README.md#message-processing-configuration) - Serialization configuration
