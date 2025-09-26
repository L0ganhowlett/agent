package org.logan;

import software.amazon.awssdk.core.document.Document;

import java.util.Map;
import java.util.Optional;

public class ToolExecutor {

    public static Document run(String toolName, Map<String, Document> input) {
        Optional<DynamicTool> tool = ToolRegistry.find(toolName);
        return tool.map(dynamicTool -> dynamicTool.execute(input)).orElse(null);
    }
}
