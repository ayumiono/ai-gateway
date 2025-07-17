package com.mysteel.ai.gateway.provider.openai.model;

import java.util.Map;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mysteel.ai.gateway.utils.JacksonUtils;

/**
 * Represents a tool the model may call. Currently, only functions are supported as a
 * tool.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FunctionTool {

    /**
     * The type of the tool. Currently, only 'function' is supported.
     */
    @JsonProperty("type")
    private Type type = Type.FUNCTION;

    /**
     * The function definition.
     */
    @JsonProperty("function")
    private Function function;

    public FunctionTool() {

    }

    /**
     * Create a tool of type 'function' and the given function definition.
     * @param type the tool type
     * @param function function definition
     */
    public FunctionTool(Type type, Function function) {
        this.type = type;
        this.function = function;
    }

    /**
     * Create a tool of type 'function' and the given function definition.
     * @param function function definition.
     */
    public FunctionTool(Function function) {
        this(Type.FUNCTION, function);
    }

    public Type getType() {
        return this.type;
    }

    public Function getFunction() {
        return this.function;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public void setFunction(Function function) {
        this.function = function;
    }

    /**
     * Create a tool of type 'function' and the given function definition.
     */
    public enum Type {

        /**
         * Function tool type.
         */
        @JsonProperty("function")
        FUNCTION

    }

    /**
     * Function definition.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Function {

        @JsonProperty("description")
        private String description;

        @JsonProperty("name")
        private String name;

        @JsonProperty("parameters")
        private Map<String, Object> parameters;

        @JsonProperty("strict")
        Boolean strict;

        @JsonIgnore
        private String jsonSchema;

        /**
         * NOTE: Required by Jackson, JSON deserialization!
         */
        @SuppressWarnings("unused")
        private Function() {
        }

        /**
         * Create tool function definition.
         * @param description A description of what the function does, used by the
         * model to choose when and how to call the function.
         * @param name The name of the function to be called. Must be a-z, A-Z, 0-9,
         * or contain underscores and dashes, with a maximum length of 64.
         * @param parameters The parameters the functions accepts, described as a JSON
         * Schema object. To describe a function that accepts no parameters, provide
         * the value {"type": "object", "properties": {}}.
         * @param strict Whether to enable strict schema adherence when generating the
         * function call. If set to true, the model will follow the exact schema
         * defined in the parameters field. Only a subset of JSON Schema is supported
         * when strict is true.
         */
        public Function(String description, String name, Map<String, Object> parameters, Boolean strict) {
            this.description = description;
            this.name = name;
            this.parameters = parameters;
            this.strict = strict;
        }

        /**
         * Create tool function definition.
         * @param description tool function description.
         * @param name tool function name.
         * @param jsonSchema tool function schema as json.
         */
        public Function(String description, String name, String jsonSchema) {
            this(description, name, JacksonUtils.jsonToMap(jsonSchema), null);
        }

        public String getDescription() {
            return this.description;
        }

        public String getName() {
            return this.name;
        }

        public Map<String, Object> getParameters() {
            return this.parameters;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public void setName(String name) {
            this.name = name;
        }

        public void setParameters(Map<String, Object> parameters) {
            this.parameters = parameters;
        }

        public Boolean getStrict() {
            return this.strict;
        }

        public void setStrict(Boolean strict) {
            this.strict = strict;
        }

        public String getJsonSchema() {
            return this.jsonSchema;
        }

        public void setJsonSchema(String jsonSchema) {
            this.jsonSchema = jsonSchema;
            if (jsonSchema != null) {
                this.parameters = JacksonUtils.jsonToMap(jsonSchema);
            }
        }

    }

}
