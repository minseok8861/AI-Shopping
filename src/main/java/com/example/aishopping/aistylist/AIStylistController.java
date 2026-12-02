package com.example.aishopping.aistylist;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai-stylist")
@RequiredArgsConstructor
public class AIStylistController {
  private final ProductRecommendationService recommendationService;

  @PostMapping("/chat")
  public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
    return recommendationService.chat(request.message(), request.history());
  }

  @ExceptionHandler(GeminiUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleUnavailable(GeminiUnavailableException exception) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(new ErrorResponse("Gemini API 키가 설정되지 않았습니다."));
  }

  @ExceptionHandler(GeminiRequestException.class)
  public ResponseEntity<ErrorResponse> handleGeminiError(GeminiRequestException exception) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("스타일 답변을 가져오지 못했습니다. 잠시 후 다시 시도해 주세요."));
  }

  public record ChatRequest(
      @NotBlank @Size(max = 1000) String message,
      @Size(max = 20) List<@Valid ChatTurn> history) {}

  public record ChatTurn(
      @NotBlank @Pattern(regexp = "user|assistant") String role,
      @NotBlank @Size(max = 12000) String text) {}

  public record ChatResponse(String reply, List<ProductRecommendationService.Recommendation> recommendations) {}

  public record ErrorResponse(String message) {}
}
