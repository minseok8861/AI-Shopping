package com.example.aishopping.aistylist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiChatServiceTest {
  @Test
  void sendsConversationToGeminiAndReturnsItsText() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    GeminiChatService service = new GeminiChatService(builder, "test-key", "gemini-test-model");

    server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "test-key"))
        .andExpect(header("Api-Revision", "2026-05-20"))
        .andExpect(jsonPath("$.model").value("gemini-test-model"))
        .andExpect(jsonPath("$.store").value(false))
        .andExpect(jsonPath("$.input[0].type").value("user_input"))
        .andExpect(jsonPath("$.input[0].content[0].text").value("지난번에 추천한 색이 뭐였지?"))
        .andExpect(jsonPath("$.input[1].type").value("model_output"))
        .andExpect(jsonPath("$.input[1].content[0].type").value("text"))
        .andExpect(jsonPath("$.input[1].content[0].text").value("검정을 추천했어요."))
        .andExpect(jsonPath("$.input[2].type").value("user_input"))
        .andExpect(jsonPath("$.input[2].content[0].text").value("검정 바지 코디 추천해줘"))
        .andRespond(withSuccess("""
            {"output_text":"검정 바지에는 밝은 니트와 코트를 매치해 보세요."}
            """, MediaType.APPLICATION_JSON));

    String reply = service.reply("검정 바지 코디 추천해줘", List.of(
        new AIStylistController.ChatTurn("user", "지난번에 추천한 색이 뭐였지?"),
        new AIStylistController.ChatTurn("assistant", "검정을 추천했어요.")));

    assertThat(reply).isEqualTo("검정 바지에는 밝은 니트와 코트를 매치해 보세요.");
    server.verify();
  }

  @Test
  void failsClearlyWhenApiKeyIsMissing() {
    GeminiChatService service = new GeminiChatService(RestClient.builder(), " ", "gemini-test-model");

    assertThatThrownBy(() -> service.reply("코디 추천해줘", List.of()))
        .isInstanceOf(GeminiUnavailableException.class);
  }
}
