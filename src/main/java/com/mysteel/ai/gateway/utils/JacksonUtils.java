package com.mysteel.ai.gateway.utils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.BeanUtils;
import org.springframework.core.KotlinDetector;
import org.springframework.util.ClassUtils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.extern.slf4j.Slf4j;


/**
 * @see org.springframework.ai.model.ModelOptionsUtils
 * @see org.springframework.ai.util.JacksonUtils
 */
@Slf4j
public class JacksonUtils {
    
    public static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS)
            .addModules(instantiateAvailableModules())
            .build()
            .configure(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT, true);
    
    private static TypeReference<HashMap<String, Object>> MAP_TYPE_REF = new TypeReference<HashMap<String, Object>>() {

    };
    
    /**
     * Instantiate well-known Jackson modules available in the classpath.
     * <p>
     * Supports the follow-modules: <code>Jdk8Module</code>, <code>JavaTimeModule</code>,
     * <code>ParameterNamesModule</code> and <code>KotlinModule</code>.
     * @return The list of instantiated modules.
     */
    @SuppressWarnings("unchecked")
    public static List<Module> instantiateAvailableModules() {
        List<Module> modules = new ArrayList<>();
        try {
            Class<? extends com.fasterxml.jackson.databind.Module> jdk8ModuleClass = (Class<? extends Module>) ClassUtils
                .forName("com.fasterxml.jackson.datatype.jdk8.Jdk8Module", null);
            com.fasterxml.jackson.databind.Module jdk8Module = BeanUtils.instantiateClass(jdk8ModuleClass);
            modules.add(jdk8Module);
        }
        catch (ClassNotFoundException ex) {
            // jackson-datatype-jdk8 not available
        }

        try {
            Class<? extends com.fasterxml.jackson.databind.Module> javaTimeModuleClass = (Class<? extends Module>) ClassUtils
                .forName("com.fasterxml.jackson.datatype.jsr310.JavaTimeModule", null);
            com.fasterxml.jackson.databind.Module javaTimeModule = BeanUtils.instantiateClass(javaTimeModuleClass);
            modules.add(javaTimeModule);
        }
        catch (ClassNotFoundException ex) {
            // jackson-datatype-jsr310 not available
        }

        try {
            Class<? extends com.fasterxml.jackson.databind.Module> parameterNamesModuleClass = (Class<? extends Module>) ClassUtils
                .forName("com.fasterxml.jackson.module.paramnames.ParameterNamesModule", null);
            com.fasterxml.jackson.databind.Module parameterNamesModule = BeanUtils
                .instantiateClass(parameterNamesModuleClass);
            modules.add(parameterNamesModule);
        }
        catch (ClassNotFoundException ex) {
            // jackson-module-parameter-names not available
        }

        // Kotlin present?
        if (KotlinDetector.isKotlinPresent()) {
            try {
                Class<? extends com.fasterxml.jackson.databind.Module> kotlinModuleClass = (Class<? extends Module>) ClassUtils
                    .forName("com.fasterxml.jackson.module.kotlin.KotlinModule", null);
                Module kotlinModule = BeanUtils.instantiateClass(kotlinModuleClass);
                modules.add(kotlinModule);
            }
            catch (ClassNotFoundException ex) {
                // jackson-module-kotlin not available
            }
        }
        return modules;
    }

	public static byte[] setField(byte[] json, String path, Object value) {
	    try {
            JsonNode node = JacksonUtils.OBJECT_MAPPER.readTree(json);
            if (node instanceof ObjectNode) {
                ObjectNode objectNode = (ObjectNode) node;
                objectNode.putPOJO(path, value);
                return objectNode.toString().getBytes();
            }
            return json;
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            return json;
        }
	}
	
    public static Optional<JsonNode> get(byte[] json, String path) {
        try {
            JsonNode node = JacksonUtils.OBJECT_MAPPER.readTree(json);
            if (node instanceof ObjectNode) {
                JsonNode f = ((ObjectNode) node).get(path);
                return Optional.ofNullable(f);
            }
            return Optional.ofNullable(null);
        } catch (IOException e) {
            return Optional.ofNullable(null);
        }
	}
	
    
	public static Optional<JsonNode> getAndRemovePath(AtomicReference<byte[]> ref, String path) {
	    try {
            JsonNode node = JacksonUtils.OBJECT_MAPPER.readTree(ref.get());
            if (node instanceof ObjectNode) {
                ObjectNode objectNode = (ObjectNode) node;
                JsonNode f = objectNode.remove(path);
                ref.set(objectNode.toString().getBytes());
                return Optional.ofNullable(f);
            }
            return Optional.ofNullable(null);
        } catch (IOException e) {
            return Optional.ofNullable(null);
        }
	}
	
	public static byte[] addStreamOptions(byte[] body) {
        try {
            JsonNode node = JacksonUtils.OBJECT_MAPPER.readTree(body);
            if (node instanceof ObjectNode) {
                ObjectNode objectNode = (ObjectNode) node;
                ObjectNode streamOptions = objectNode.putObject("stream_options");
                streamOptions.put("include_usage", true);
                return objectNode.toString().getBytes();
            }
            return body;
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            return body;
        }
	}
	
	public static byte[] mustWriteValueAsBytes(Object entity) {
	    try {
            return OBJECT_MAPPER.writeValueAsBytes(entity);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("jackson process error");
        }
	}
	
	/**
     * Converts the given JSON string to a Map of String and Object using the default
     * ObjectMapper.
     * @param json the JSON string to convert to a Map.
     * @return the converted Map.
     */
    public static Map<String, Object> jsonToMap(String json) {
        return jsonToMap(json, OBJECT_MAPPER);
    }

    /**
     * Converts the given JSON string to a Map of String and Object using a custom
     * ObjectMapper.
     * @param json the JSON string to convert to a Map.
     * @param objectMapper the ObjectMapper to use for deserialization.
     * @return the converted Map.
     */
    public static Map<String, Object> jsonToMap(String json, ObjectMapper objectMapper) {
        try {
            return objectMapper.readValue(json, MAP_TYPE_REF);
        }
        catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
    
    /**
     * Converts the given JSON string to an Object of the given type.
     * @param <T> the type of the object to return.
     * @param json the JSON string to convert to an object.
     * @param type the type of the object to return.
     * @return Object instance of the given type.
     */
    public static <T> T jsonToObject(String json, Class<T> type) {
        try {
            
            return OBJECT_MAPPER.readValue(json, type);
        }
        catch (Exception e) {
            throw new RuntimeException("Failed to json: " + json, e);
        }
    }
}
