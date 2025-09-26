package org.logan;

import java.util.*;

public class ToolRegistry {
    private static final Map<String, DynamicTool> tools = new HashMap<>();

    public static void register(DynamicTool tool) {
        tools.put(tool.getName(), tool);
    }

    public static DynamicTool get(String name) {
        return tools.get(name);
    }

    public static Collection<DynamicTool> all() {
        return tools.values();
    }
}
