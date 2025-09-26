package org.logan.controller;

import org.logan.DynamicTool;
import org.logan.ToolRegistry;
import org.logan.dto.ToolRequest;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.core.SdkNumber;
import software.amazon.awssdk.core.document.Document;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/tools")
public class ToolController {

    @PostMapping("/register")
    public String registerTool(@RequestBody ToolRequest request) {
        // ✅ Convert incoming schema into Document recursively
        Document schema = convertToDocument(request.getSchema());

        DynamicTool tool = new DynamicTool(
                request.getName(),
                request.getDescription(),
                schema,
                input -> {
                    System.out.println("▶ Tool invoked: " + request.getName() + " with input: " + input);
                    // Echo minimal result
                    return Document.fromMap(Map.of("status", Document.fromString("ok")));
                }
        );

        ToolRegistry.register(tool);
        return "✅ Tool registered: " + tool.getName();
    }

    @GetMapping("/list")
    public Object listTools() {
        return ToolRegistry.all().stream()
                .map(tool -> Map.of(
                        "name", tool.getName(),
                        "description", tool.toToolSpec().description(),
                        "schema", documentToPlainMap(tool.toToolSpec().inputSchema().json())
                ))
                .toList();
    }

    // ------------------------
    // Helpers
    // ------------------------

    // Convert raw JSON (Map/List/values) into AWS Document
    private static Document convertToDocument(Object value) {
        if (value instanceof Map<?, ?> map) {
            return Document.fromMap(map.entrySet().stream()
                    .collect(Collectors.toMap(
                            e -> e.getKey().toString(),
                            e -> convertToDocument(e.getValue())
                    )));
        } else if (value instanceof List<?> list) {
            return Document.fromList(list.stream()
                    .map(ToolController::convertToDocument)
                    .toList());
        } else if (value instanceof String s) {
            return Document.fromString(s);
        } else if (value instanceof Number n) {
            return Document.fromNumber((SdkNumber) n);
        } else if (value instanceof Boolean b) {
            return Document.fromBoolean(b);
        }
        return Document.fromNull();
    }

    // Convert Document back to plain Map/List for JSON responses
    private static Object documentToPlainMap(Document doc) {
        if (doc.isMap()) {
            Map<String, Object> out = new LinkedHashMap<>();
            doc.asMap().forEach((k, v) -> out.put(k, documentToPlainMap(v)));
            return out;
        } else if (doc.isList()) {
            return doc.asList().stream()
                    .map(ToolController::documentToPlainMap)
                    .toList();
        } else if (doc.isString()) {
            return doc.asString();
        } else if (doc.isNumber()) {
            return doc.asNumber().intValue();
        } else if (doc.isBoolean()) {
            return doc.asBoolean();
        }
        return null;
    }
}
