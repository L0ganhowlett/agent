package org.logan.controller;

import org.logan.*;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.bedrockruntime.model.*;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private static final String modelId =
            "arn:aws:bedrock:ap-south-1:677276091726:inference-profile/apac.amazon.nova-lite-v1:0";

    private static final int maxRecursions = 5;

    private static final String systemPrompt = """
            You are a helpful assistant. 
            Use the registered tools for all factual operations.
            - Only call tools when needed.
            - Always show reasoning briefly before result.
            - If tool fails, apologize and explain.
            - Keep answers concise and accurate.
            """;

    private final BedrockActions bedrockActions;
    private final ToolRegistry toolRegistry;

    // Store chat history per session
    private final Map<String, List<Message>> sessions = new ConcurrentHashMap<>();

    public ChatController(BedrockActions bedrockActions, ToolRegistry toolRegistry) {
        this.bedrockActions = bedrockActions;
        this.toolRegistry = toolRegistry;
    }

    @PostMapping("/{sessionId}")
    public Map<String, Object> chat(
            @PathVariable String sessionId,
            @RequestBody Map<String, String> body
    ) {
        String userInput = body.get("message");

        List<Message> conversation = sessions.computeIfAbsent(sessionId, k -> new ArrayList<>());

        conversation.add(Message.builder()
                .role(ConversationRole.USER)
                .content(List.of(ContentBlock.builder().text(userInput).build()))
                .build());

        List<Map<String, Object>> collectedEvents = new ArrayList<>();

        ConverseResponse response = sendConversationToBedrock(conversation);
        processModelResponse(response, conversation, maxRecursions, collectedEvents);

        return Map.of(
                "stopReason", response.stopReasonAsString(),
                "events", collectedEvents
        );
    }


    private void processModelResponse(
            ConverseResponse modelResponse,
            List<Message> conversation,
            int maxRecursion,
            List<Map<String, Object>> collectedEvents
    ) {
        if (maxRecursion <= 0) {
            collectedEvents.add(Map.of("type", "system", "message", "⚠️ Maximum recursion depth reached."));
            return;
        }

        conversation.add(modelResponse.output().message());

        String stopReason = modelResponse.stopReasonAsString();
        if ("tool_use".equals(stopReason)) {
            handleToolUse(modelResponse.output(), conversation, maxRecursion - 1, collectedEvents);
        } else if ("end_turn".equals(stopReason)) {
            modelResponse.output().message().content().forEach(c -> {
                if (c.text() != null) {
                    collectedEvents.add(Map.of("type", "model", "message", c.text()));
                }
            });
        }
    }

    private void handleToolUse(
            ConverseOutput modelResponse,
            List<Message> conversation,
            int maxRecursion,
            List<Map<String, Object>> collectedEvents
    ) {
        List<ContentBlock> toolResults = new ArrayList<>();

        for (ContentBlock contentBlock : modelResponse.message().content()) {
            if (contentBlock.text() != null && !contentBlock.text().isEmpty()) {
                collectedEvents.add(Map.of("type", "model", "message", contentBlock.text()));
            }

            if (contentBlock.toolUse() != null) {
                ToolUseBlock useBlock = contentBlock.toolUse();

                // log the tool request
                collectedEvents.add(Map.of(
                        "type", "tool_request",
                        "tool", useBlock.name(),
                        "input", useBlock.input().asMap()
                ));

                ToolResponse toolResponse = invokeTool(useBlock);

                ToolResultContentBlock block = ToolResultContentBlock.builder()
                        .json(toolResponse.getContent())
                        .build();

                ToolResultBlock toolResultBlock = ToolResultBlock.builder()
                        .toolUseId(toolResponse.getToolUseId())
                        .content(List.of(block))
                        .build();

                ContentBlock wrappedResult = ContentBlock.builder()
                        .toolResult(toolResultBlock)
                        .build();

                toolResults.add(wrappedResult);

                // log the tool result
                collectedEvents.add(Map.of(
                        "type", "tool_result",
                        "tool", useBlock.name(),
                        "output", toolResponse.getContent().asMap()
                ));
            }
        }

        conversation.add(Message.builder()
                .role(ConversationRole.USER)
                .content(toolResults)
                .build());

        ConverseResponse response = sendConversationToBedrock(conversation);
        processModelResponse(response, conversation, maxRecursion, collectedEvents);
    }




    private void processModelResponse(ConverseResponse modelResponse, List<Message> conversation, int maxRecursion) {
        if (maxRecursion <= 0) {
            throw new RuntimeException("⚠️ Maximum recursion depth reached.");
        }

        conversation.add(modelResponse.output().message());

        String stopReason = modelResponse.stopReasonAsString();
        if ("tool_use".equals(stopReason)) {
            handleToolUse(modelResponse.output(), conversation, maxRecursion - 1);
        }
    }

    private void handleToolUse(ConverseOutput modelResponse, List<Message> conversation, int maxRecursion) {
        List<ContentBlock> toolResults = new ArrayList<>();

        for (ContentBlock contentBlock : modelResponse.message().content()) {
            if (contentBlock.toolUse() != null) {
                ToolResponse toolResponse = invokeTool(contentBlock.toolUse());

                ToolResultContentBlock block = ToolResultContentBlock.builder()
                        .json(toolResponse.getContent())
                        .build();

                ToolResultBlock toolResultBlock = ToolResultBlock.builder()
                        .toolUseId(toolResponse.getToolUseId())
                        .content(List.of(block))
                        .build();

                toolResults.add(ContentBlock.builder().toolResult(toolResultBlock).build());
            }
        }

        // Feed tool results back to model
        conversation.add(Message.builder()
                .role(ConversationRole.USER)
                .content(toolResults)
                .build());

        ConverseResponse response = sendConversationToBedrock(conversation);
        processModelResponse(response, conversation, maxRecursion);
    }

    private ToolResponse invokeTool(ToolUseBlock payload) {
        String toolName = payload.name();
        DynamicTool tool = toolRegistry.get(toolName);

        if (tool == null) {
            throw new IllegalArgumentException("Unknown tool: " + toolName);
        }

        // Already a Map<String, Document>, no need to reconvert
        Map<String, Document> inputData = payload.input().asMap();

        System.out.println("🔧 Invoking " + toolName + " with " + inputData);

        Document result = tool.execute(inputData);

        ToolResponse response = new ToolResponse();
        response.setToolUseId(payload.toolUseId());
        response.setContent(result);
        return response;
    }


    private ConverseResponse sendConversationToBedrock(List<Message> conversation) {
        List<ToolSpecification> toolSpecs = toolRegistry.all().stream()
                .map(DynamicTool::toToolSpec)
                .toList();

        return bedrockActions.sendConverseRequestAsync(modelId, systemPrompt, conversation, toolSpecs);
    }

    // ✅ Converts any incoming JSON payload into Document
    private Map<String, Document> toDocumentMap(Map<String, ?> raw) {
        Map<String, Document> result = new HashMap<>();
        raw.forEach((k, v) -> result.put(k, convertToDocument(v)));
        return result;
    }

    private Document convertToDocument(Object v) {
        if (v == null) return Document.fromNull();
        if (v instanceof String s) return Document.fromString(s);
        if (v instanceof Integer i) return Document.fromNumber(i);
        if (v instanceof Long l) return Document.fromNumber(l);
        if (v instanceof Double d) return Document.fromNumber(d);
        if (v instanceof Boolean b) return Document.fromBoolean(b);
        if (v instanceof Map<?, ?> m) {
            return Document.fromMap(toDocumentMap((Map<String, ?>) m));
        }
        if (v instanceof List<?> list) {
            return Document.fromList(list.stream().map(this::convertToDocument).toList());
        }
        throw new IllegalArgumentException("Unsupported type: " + v.getClass());
    }
}
