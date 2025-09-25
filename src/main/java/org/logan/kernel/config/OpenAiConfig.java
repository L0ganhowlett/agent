package org.logan.kernel.config;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenAiConfig {

    private final OpenAiProperties props;

    public OpenAiConfig(OpenAiProperties props) {
        this.props = props;
    }

    @Bean
    public OpenAIClient openAIClient() {
        return OpenAIOkHttpClient.builder()
                .apiKey(props.getApiKey())
                .build();
    }
}
