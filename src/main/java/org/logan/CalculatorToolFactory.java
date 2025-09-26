package org.logan;

import software.amazon.awssdk.core.SdkNumber;
import software.amazon.awssdk.core.document.Document;

import java.util.List;
import java.util.Map;

public class CalculatorToolFactory {

    public static DynamicTool create() {
        // JSON schema for the tool
        Document schema = Document.fromMap(Map.of(
                "type", Document.fromString("object"),
                "properties", Document.fromMap(Map.of(
                        "operation", Document.fromMap(Map.of(
                                "type", Document.fromString("string"),
                                "description", Document.fromString("The math operation to perform: add, subtract, multiply, divide")
                        )),
                        "numbers", Document.fromMap(Map.of(
                                "type", Document.fromString("array"),
                                "items", Document.fromMap(Map.of("type", Document.fromString("number"))),
                                "description", Document.fromString("The list of numbers to apply the operation to")
                        ))
                )),
                "required", Document.fromList(List.of(
                        Document.fromString("operation"),
                        Document.fromString("numbers")
                ))
        ));

        // Define executor
        return new DynamicTool(
                "Calculator_Tool",
                "Perform basic math operations (add, subtract, multiply, divide) on a list of numbers",
                schema,
                input -> {
                    if (!input.containsKey("operation") || !input.containsKey("numbers")) {
                        throw new IllegalArgumentException("❌ Missing required arguments: 'operation' and/or 'numbers'");
                    }

                    String operation = input.get("operation").asString();
                    List<Double> numbers = input.get("numbers").asList().stream()
                            .map(Document::asNumber)
                            .map(SdkNumber::doubleValue)
                            .toList();

                    if (numbers.isEmpty()) {
                        throw new IllegalArgumentException("❌ 'numbers' list cannot be empty");
                    }

                    double result;
                    switch (operation.toLowerCase()) {
                        case "add" -> result = numbers.stream().mapToDouble(Double::doubleValue).sum();
                        case "subtract" -> result = numbers.stream().reduce((a, b) -> a - b).orElseThrow();
                        case "multiply" -> result = numbers.stream().reduce((a, b) -> a * b).orElseThrow();
                        case "divide" -> {
                            if (numbers.contains(0.0)) {
                                throw new ArithmeticException("❌ Division by zero is not allowed");
                            }
                            result = numbers.stream().reduce((a, b) -> a / b).orElseThrow();
                        }
                        default -> throw new IllegalArgumentException("❌ Unsupported operation: " + operation);
                    }

                    // Always wrap result as JSON object
                    return Document.fromMap(Map.of("result", Document.fromNumber(SdkNumber.fromDouble(result))));
                }
        );
    }
}
