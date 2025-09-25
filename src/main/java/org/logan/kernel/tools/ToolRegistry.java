package org.logan.kernel.tools;

import org.logan.kernel.agent.Agent;
import org.logan.kernel.annotations.ToolDef;

import java.lang.reflect.Method;
import java.util.*;

public class ToolRegistry {
    private final Map<String, DynamicTool> tools = new HashMap<>();

    public void registerAgent(Agent agent) {
        for (Method m : agent.getClass().getDeclaredMethods()) {
            if (m.isAnnotationPresent(ToolDef.class)) {
                ToolDef def = m.getAnnotation(ToolDef.class);

                DynamicTool tool = new DynamicTool(def.name(), args -> {
                    try {
                        // Only map args when LLM actually calls it
                        Object[] paramValues = Arrays.stream(m.getParameters())
                                .map(p -> {
                                    Object value = args.get(p.getName());
                                    // Handle primitive null safety
                                    if (value == null && p.getType().isPrimitive()) {
                                        if (p.getType() == int.class) return 0;
                                        if (p.getType() == boolean.class) return false;
                                        if (p.getType() == double.class) return 0.0d;
                                        // ... add other primitives as needed
                                    }
                                    return value;
                                })
                                .toArray();

                        return m.invoke(agent, paramValues);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                tools.put(def.name(), tool);
            }
        }
    }

    public Collection<DynamicTool> getTools() {
        return tools.values();
    }

    public Object call(String name, String args) {
        DynamicTool tool = tools.get(name);
        if (tool == null) {
            throw new IllegalArgumentException("No tool registered with name: " + name);
        }
        tool.setArgs(args);
        return tool.execute();
    }
}
