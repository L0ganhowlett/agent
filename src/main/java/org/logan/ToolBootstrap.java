package org.logan;

import org.springframework.stereotype.Component;

@Component
public class ToolBootstrap {

    public ToolBootstrap() {
        registerAll();
    }

    /**
     * Register all tools here.
     */
    public static void registerAll() {
        // ✅ Register Calculator Tool using the factory
        ToolRegistry.register(CalculatorToolFactory.create());
        System.out.println("✅ Calculator_Tool registered with ToolRegistry");

        // 🔮 Future: Add more tools easily
        // ToolRegistry.register(WeatherToolFactory.create());
        // ToolRegistry.register(CurrencyConverterToolFactory.create());
    }
}
