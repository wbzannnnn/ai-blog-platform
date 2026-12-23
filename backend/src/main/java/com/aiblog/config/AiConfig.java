package com.aiblog.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class AiConfig {

    /**
     * 自定义 RestClient，配置超时时间
     */
    @Bean
    public RestClient.Builder restClientBuilder() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // 连接超时：60秒
        factory.setConnectTimeout((int) Duration.ofSeconds(60).toMillis());
        // 读取超时：120秒
        factory.setReadTimeout((int) Duration.ofSeconds(120).toMillis());
        return RestClient.builder().requestFactory(factory);
    }

    // 生成和审核都是单次请求，检索历史由 SearchAgentService 按账号隔离。
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }
}
