package org.logan.kernel.agent;

import org.logan.kernel.annotations.ToolDef;

public class CalculatorAgent implements Agent {

    @Override
    public String getId() {
        return "calc-1";
    }

    @Override
    public String getType() {
        return "Calculator";
    }

    @ToolDef(name = "add", description = "Adds two integers")
    public int add(int a, int b) {
        return a + b;
    }

    @ToolDef(name = "multiply", description = "Multiplies two integers")
    public int multiply(int a, int b) {
        return a * b;
    }
}
