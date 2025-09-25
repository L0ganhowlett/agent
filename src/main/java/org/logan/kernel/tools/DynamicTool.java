package org.logan.kernel.tools;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.openai.core.JsonValue;
import com.openai.models.ChatCompletionTool;
import com.openai.models.FunctionDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.openai.models.FunctionParameters;

import java.util.Collections;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.DoubleStream;

@JsonClassDescription("Generic dynamic tool wrapper")
public class DynamicTool {
    @JsonPropertyDescription("Name of the tool")
    public String name;

    @JsonPropertyDescription("Arguments as a map (key = parameter name)")
    public Map<String, Object> args = Collections.emptyMap();

    private transient Function<Map<String, Object>, Object> executor;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public DynamicTool() {}

    public DynamicTool(String name, Function<Map<String, Object>, Object> executor) {
        this.name = name;
        this.executor = executor;
    }

    /**
     * Allow setting arguments as a raw JSON string (from fn.arguments()).
     */
    public void setArgs(String jsonArgs) {
        try {
            this.args = MAPPER.readValue(jsonArgs, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse tool arguments JSON: " + jsonArgs, e);
        }
    }

    /**
     * Allow setting arguments as a map (from fn.argumentsAsMap()).
     */
    public void setArgs(Map<String, Object> args) {
        this.args = args;
    }

    public Object execute() {
        if (executor == null) {
            throw new IllegalStateException("Executor not set for tool: " + name);
        }
        return executor.apply(args);
    }

    public void setExecutor(Function<Map<String, Object>, Object> executor) {
        this.executor = executor;
    }

    /**
     * Build an OpenAI ChatCompletionTool definition for this dynamic tool.
     */

    public ChatCompletionTool toChatCompletionTool(String description) {
        FunctionParameters params = FunctionParameters.builder()
                .putAdditionalProperty("type", JsonValue.from(("object")))
                .putAdditionalProperty("properties", JsonValue.from(Map.of(
                        "a", Map.of(
                                "type", "integer",
                                "description", "First number"
                        ),
                        "b", Map.of(
                                "type", "integer",
                                "description", "Second number"
                        )
                )))
                .putAdditionalProperty("required", JsonValue.from((new String[]{"a", "b"})))
                .build();

        return ChatCompletionTool.builder()
                .function(
                        FunctionDefinition.builder()
                                .name(this.name)
                                .description(description != null ? description : "Dynamic tool: " + this.name)
                                .parameters(params)
                                .build()
                )
                .build();
    }



}
