package com.example.aishopping.aistylist;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class GeminiClientConfiguration {
  @Bean
  RestClient.Builder geminiRestClientBuilder() {
    return RestClient.builder();
  }
}
