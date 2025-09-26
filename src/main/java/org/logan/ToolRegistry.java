package org.logan;

import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ToolRegistry {
    private static final Map<String, DynamicTool> tools = new HashMap<>();

    public static void register(DynamicTool tool) {
        tools.put(tool.getName(), tool);
    }

    public static DynamicTool get(String name) {
        return tools.get(name);
    }

    public static Optional<DynamicTool> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public static Collection<DynamicTool> all() {
        return tools.values();
    }
}
