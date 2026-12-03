package com.example.aishopping.aistylist;

import com.example.aishopping.product.ProductResponseDto;
import com.example.aishopping.product.ProductService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProductRecommendationService {
  private final ProductService productService;
  private final GeminiChatService geminiChatService;

  public AIStylistController.ChatResponse chat(String message, List<AIStylistController.ChatTurn> history) {
    Map<Long, Candidate> candidates = availableCandidates();
    if (candidates.isEmpty()) {
      return new AIStylistController.ChatResponse(
          "현재 추천할 수 있는 재고 상품이 없어요. 상품이 준비되면 다시 찾아주세요.", List.of());
    }

    var result = geminiChatService.reply(message, history,
        candidates.values().stream().map(Candidate::context).toList());
    // Re-read after the external call so cards use current DB values, including stock.
    Map<Long, Candidate> current = availableCandidates();
    List<Recommendation> recommendations = new ArrayList<>();
    var selectedProducts = new HashSet<Long>();
    for (Long id : result.variantIds()) {
      if (!candidates.containsKey(id) || !current.containsKey(id)) throw new GeminiRequestException();
      Recommendation item = current.get(id).recommendation();
      if (selectedProducts.add(item.productId())) recommendations.add(item);
    }
    return new AIStylistController.ChatResponse(result.reply(), recommendations);
  }

  private Map<Long, Candidate> availableCandidates() {
    Map<Long, Candidate> result = new LinkedHashMap<>();
    for (ProductResponseDto product : productService.getProducts()) {
      if (product.getVariants() == null) continue;
      for (var option : product.getVariants()) {
        if (option.getStockQuantity() == null || option.getStockQuantity() <= 0) continue;
        if (result.size() >= 100) return result;
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("variantId", option.getId());
        context.put("productId", product.getId());
        context.put("name", product.getProductName());
        context.put("category", product.getCategory());
        context.put("subCategory", product.getSubCategory());
        context.put("gender", product.getGender());
        context.put("price", product.getPrice());
        context.put("currency", product.getCurrency());
        context.put("color", option.getColor());
        context.put("size", option.getSize());
        context.put("fit", product.getFit());
        context.put("pattern", product.getPattern());
        if (product.getAiMetadata() != null) {
          for (String tag : List.of("styleTags", "occasionTags", "seasonTags", "layeringRoles")) {
            context.put(tag, product.getAiMetadata().path(tag));
          }
        }
        Recommendation recommendation = new Recommendation(product.getId(), option.getId(), option.getSku(),
            product.getProductName(), product.getPrice(), product.getCurrency(), option.getColor(),
            option.getSize(), option.getStockQuantity(), option.getImageUrl());
        result.put(option.getId(), new Candidate(context, recommendation));
      }
    }
    return result;
  }

  private record Candidate(Map<String, Object> context, Recommendation recommendation) {}

  public record Recommendation(Long productId, Long variantId, String sku, String productName,
      Integer price, String currency, String color, String size, Integer stockQuantity, String imageUrl) {}
}
