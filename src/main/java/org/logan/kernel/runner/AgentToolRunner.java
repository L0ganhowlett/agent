package org.logan.kernel.runner;

import com.openai.client.OpenAIClient;
import com.openai.models.*;
import org.logan.kernel.agent.CalculatorAgent;
import org.logan.kernel.tools.DynamicTool;
import org.logan.kernel.tools.ToolRegistry;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Scanner;

@Component
public class AgentToolRunner implements CommandLineRunner {

    private final OpenAIClient client;

    public AgentToolRunner(OpenAIClient client) {
        this.client = client;
    }

    @Override
    public void run(String... args) {
        ToolRegistry registry = new ToolRegistry();
        registry.registerAgent(new CalculatorAgent());

        // Maintain a single conversation state
        ChatCompletionCreateParams.Builder conversation = ChatCompletionCreateParams.builder()
                .model("gpt-4o-mini")
                .maxCompletionTokens(512);

        // Attach all registered tools once
        for (DynamicTool tool : registry.getTools()) {
            conversation.addTool(tool.toChatCompletionTool("Auto Generated tool"));
        }

        Scanner scanner = new Scanner(System.in);
        System.out.println("💬 Chat started! Type 'exit' to quit.");

        while (true) {
            System.out.print("You: ");
            String userInput = scanner.nextLine();
            if ("exit".equalsIgnoreCase(userInput.trim())) {
                break;
            }

            // Add user message into conversation
            conversation.addUserMessage(userInput);

            boolean waitingForAnswer = true;
            while (waitingForAnswer) {
                var response = client.chat().completions().create(conversation.build());
                var choice = response.choices().get(0);
                var message = choice.message();

                // Track conversation
                conversation.addMessage(message);

                if (message.toolCalls().isPresent() && !message.toolCalls().get().isEmpty()) {
                    for (var toolCall : message.toolCalls().get()) {
                        ChatCompletionMessageToolCall.Function fn = toolCall.function();
                        String argsJson = fn.arguments();

                        // Execute tool
                        Object result = registry.call(fn.name(), argsJson);

                        // Feed tool result back
                        conversation.addMessage(
                                ChatCompletionToolMessageParam.builder()
                                        .toolCallId(toolCall.id())
                                        .content(result.toString())
                                        .build()
                        );
                    }
                } else {
                    // Final response
                    message.content().ifPresent(content -> System.out.println("🤖: " + content));
                    waitingForAnswer = false;
                }
            }
        }

        System.out.println("👋 Chat ended.");
    }
}
