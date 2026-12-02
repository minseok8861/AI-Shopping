package com.example.aishopping.aistylist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class GeminiChatService {
  private static final String SYSTEM_INSTRUCTION = """
      너는 ONDO의 AI 스타일리스트 도도(DODO)야. 한국어로 친근하고 간결하게 답해.
      사용자의 예산, 상황, 선호 색상과 체형 조건을 먼저 고려해 현실적인 코디 조언을 해.
      카탈로그에 확인되지 않은 상품명, 가격, 재고를 사실처럼 만들어내지 말고 일반적인 스타일 제안으로 표현해.
      패션과 무관한 요청에는 짧게 답한 뒤 스타일 상담도 도와줄 수 있다고 안내해.
      답변은 일반 텍스트로 작성해. 단어 강조를 위한 **, *, __ 같은 마크다운 기호는 사용하지 마.
      번호 목록은 각 항목을 반드시 새 줄에서 시작하고, 항목 사이에는 빈 줄을 하나 넣어.
      예를 들어 1. 추천 코디 다음에 내용을 적고, 빈 줄을 넣은 뒤 2. 추천 코디를 작성해.
      추천 아이템, 신발, 설명도 각각 줄을 나눠서 한 문단에 길게 이어 쓰지 마.
      """;

  private final RestClient restClient;
  private final String apiKey;
  private final String model;

  public GeminiChatService(
      RestClient.Builder restClientBuilder,
      @Value("${gemini.api-key:}") String apiKey,
      @Value("${gemini.model:gemini-4-hydrogen}") String model) {
    this.restClient = restClientBuilder
        .baseUrl("https://generativelanguage.googleapis.com/v1beta")
        .build();
    this.apiKey = apiKey;
    this.model = model;
  }

  public String reply(String message, List<AIStylistController.ChatTurn> history) {
    if (apiKey == null || apiKey.isBlank()) {
      throw new GeminiUnavailableException();
    }

    List<Map<String, Object>> input = new ArrayList<>();
    if (history != null) {
      history.forEach(turn -> input.add(step(turn.role(), turn.text())));
    }
    input.add(step("user", message));

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("model", model);
    body.put("system_instruction", SYSTEM_INSTRUCTION);
    body.put("store", false);
    body.put("input", input);

    try {
      Map<?, ?> response = restClient.post()
          .uri("/interactions")
          .header("x-goog-api-key", apiKey)
          .header("Api-Revision", "2026-05-20")
          .contentType(MediaType.APPLICATION_JSON)
          .body(body)
          .retrieve()
          .body(Map.class);
      String reply = extractReply(response);
      if (reply == null || reply.isBlank()) {
        throw new GeminiRequestException();
      }
      return reply.replace("**", "").trim();
    } catch (RestClientException exception) {
      // Do not expose upstream error bodies: they may contain sensitive request details.
      throw new GeminiRequestException();
    }
  }

  private Map<String, Object> step(String role, String text) {
    Map<String, Object> step = new LinkedHashMap<>();
    step.put("type", "assistant".equals(role) ? "model_output" : "user_input");
    step.put("content", List.of(Map.of("type", "text", "text", text)));
    return step;
  }

  private String extractReply(Map<?, ?> response) {
    if (response == null) return null;
    Object outputText = response.get("output_text");
    if (outputText instanceof String text && !text.isBlank()) return text;

    Object stepsValue = response.get("steps");
    if (!(stepsValue instanceof List<?> steps)) return null;
    StringBuilder text = new StringBuilder();
    for (Object stepValue : steps) {
      if (!(stepValue instanceof Map<?, ?> step)) continue;
      Object type = step.get("type");
      if (!"model_output".equals(type)) continue;
      Object content = step.get("content");
      if (content instanceof String value) text.append(value);
      else if (content instanceof List<?> blocks) {
        for (Object blockValue : blocks) {
          if (blockValue instanceof Map<?, ?> block && block.get("text") instanceof String value) {
            text.append(value);
          }
        }
      }
    }
    return text.toString();
  }
}

class GeminiUnavailableException extends RuntimeException {}

class GeminiRequestException extends RuntimeException {}
