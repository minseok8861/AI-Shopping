package com.example.aishopping.aistylist;

import com.example.aishopping.product.ProductResponseDto;
import com.example.aishopping.product.ProductService;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProductRecommendationServiceTest {
  private final ProductService products = mock(ProductService.class);
  private final GeminiChatService gemini = mock(GeminiChatService.class);
  private final ProductRecommendationService service = new ProductRecommendationService(products, gemini);

  @Test
  void usesOnlyInStockCandidatesAndReturnsFreshDbCardValues() {
    when(products.getProducts()).thenReturn(List.of(product(31000, 3)), List.of(product(32000, 2)));
    when(gemini.reply(anyString(), anyList(), anyList())).thenAnswer(invocation -> {
      List<java.util.Map<String, Object>> candidates = invocation.getArgument(2);
      assertThat(candidates).hasSize(1);
      assertThat(candidates.getFirst()).containsEntry("variantId", 11L).containsEntry("price", 31000);
      return new GeminiChatService.ModelReply("데님을 추천해요.", List.of(11L, 11L));
    });

    var response = service.chat("바지 추천해줘", List.of());
    assertThat(response.recommendations()).hasSize(1);
    var card = response.recommendations().getFirst();
    assertThat(card.price()).isEqualTo(32000);
    assertThat(card.stockQuantity()).isEqualTo(2);
    assertThat(card.sku()).isEqualTo("DENIM-M");
    assertThat(card.imageUrl()).isEqualTo("/catalog53/BOT001.png");
  }

  @Test
  void rejectsModelIdsOutsideTheProvidedCatalog() {
    when(products.getProducts()).thenReturn(List.of(product(31000, 3)));
    when(gemini.reply(anyString(), anyList(), anyList()))
        .thenReturn(new GeminiChatService.ModelReply("없는 상품", List.of(999L)));
    assertThatThrownBy(() -> service.chat("추천", List.of())).isInstanceOf(GeminiRequestException.class);
  }

  @Test
  void rejectsOptionsThatSellOutDuringGeneration() {
    when(products.getProducts()).thenReturn(List.of(product(31000, 3)), List.of(product(31000, 0)));
    when(gemini.reply(anyString(), anyList(), anyList()))
        .thenReturn(new GeminiChatService.ModelReply("데님", List.of(11L)));
    assertThatThrownBy(() -> service.chat("추천", List.of())).isInstanceOf(GeminiRequestException.class);
  }

  @Test
  void handlesAnEmptyCatalogWithoutCallingGemini() {
    when(products.getProducts()).thenReturn(List.of(product(31000, 0)));
    assertThat(service.chat("추천", List.of()).recommendations()).isEmpty();
    verifyNoInteractions(gemini);
  }

  private ProductResponseDto product(int price, int stock) {
    var product = new ProductResponseDto();
    product.setId(1L);
    product.setProductName("와이드 데님");
    product.setCategory("BOTTOM");
    product.setPrice(price);
    product.setCurrency("KRW");
    var option = new ProductResponseDto.VariantDto();
    option.setId(11L);
    option.setSku("DENIM-M");
    option.setColor("BLUE");
    option.setSize("M");
    option.setStockQuantity(stock);
    option.setImageUrl("/catalog53/BOT001.png");
    var soldOut = new ProductResponseDto.VariantDto();
    soldOut.setId(12L);
    soldOut.setStockQuantity(0);
    product.setVariants(List.of(option, soldOut));
    return product;
  }
}
