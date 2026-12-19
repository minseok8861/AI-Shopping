package com.example.aishopping.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.node.JsonNodeFactory;

@SpringBootTest
@Transactional // 각 테스트 종료 후 INSERT/UPDATE 전부 자동 롤백 -> 원래 DB 상태 유지
class ProductSalesSortIntegrationTest {

  @Autowired private ProductRepository productRepository;
  @Autowired private ProductService productService;

  @Test
  void 인기순_정렬과_동점_id내림차순_페이징() {
    String tag = "ONDOPOP_" + UUID.randomUUID().toString().substring(0, 8);

    Product p1 = saveTestProduct(tag, "A"); // 가장 낮은 id
    Product p2 = saveTestProduct(tag, "B"); // 중간 id
    Product p3 = saveTestProduct(tag, "C"); // 가장 높은 id

    productService.increaseSalesCount(p1.getId(), 15);
    productService.increaseSalesCount(p2.getId(), 50);
    productService.increaseSalesCount(p3.getId(), 50);

    Sort popularSort = Sort.by(Sort.Direction.DESC, "salesCount", "id");

    // page=0, size=2 -> 50개 동점이면 id 큰 순(p3 -> p2)
    Page<Product> page0 =
        productRepository.findByFilters(
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            tag,
            PageRequest.of(0, 2, popularSort));

    assertThat(page0.getTotalElements()).isEqualTo(3);
    assertThat(page0.getContent())
        .extracting(Product::getId)
        .containsExactly(p3.getId(), p2.getId());

    // page=1, size=2 -> 나머지 1건(p1)
    Page<Product> page1 =
        productRepository.findByFilters(
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            tag,
            PageRequest.of(1, 2, popularSort));

    assertThat(page1.getContent()).extracting(Product::getId).containsExactly(p1.getId());
  }

  @Test
  void 판매량_증감_원자적_처리와_예외_검증() {
    String tag = "ONDOSALE_" + UUID.randomUUID().toString().substring(0, 8);
    Product saved = saveTestProduct(tag, "S");
    Long id = saved.getId();

    productService.increaseSalesCount(id, 10);
    assertThat(productRepository.findById(id).orElseThrow().getSalesCount()).isEqualTo(10L);

    productService.decreaseSalesCount(id, 4);
    assertThat(productRepository.findById(id).orElseThrow().getSalesCount()).isEqualTo(6L);

    // 보유 판매량(6)보다 많이 차감(7) -> 409 및 기존 값 유지
    assertThatThrownBy(() -> productService.decreaseSalesCount(id, 7))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
    assertThat(productRepository.findById(id).orElseThrow().getSalesCount()).isEqualTo(6L);

    // 정확히 0까지 차감 가능
    productService.decreaseSalesCount(id, 6);
    assertThat(productRepository.findById(id).orElseThrow().getSalesCount()).isEqualTo(0L);

    // 0 이하 수량 -> 400
    assertThatThrownBy(() -> productService.increaseSalesCount(id, 0))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThatThrownBy(() -> productService.decreaseSalesCount(id, -3))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);

    // 없는 상품 -> 404
    assertThatThrownBy(() -> productService.increaseSalesCount(999_999_999L, 1))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThatThrownBy(() -> productService.decreaseSalesCount(999_999_999L, 1))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  private Product saveTestProduct(String tag, String suffix) {
    Product p = new Product();
    p.setProductCode(tag + "-" + suffix);
    p.setProductName("테스트 상품 " + tag + " " + suffix);
    p.setCategory("TOP");
    p.setSubCategory("SHIRT");
    p.setGender("UNISEX");
    p.setPrice(50000);
    p.setCurrency("KRW");
    p.setPattern("SOLID");
    p.setFit("OVERSIZED");
    p.setLength("REGULAR");
    p.setSleeveLength("LONG");
    p.setNeckline("COLLAR");
    p.setAiMetadata(JsonNodeFactory.instance.objectNode());
    p.setSalesCount(0L);
    return productRepository.save(p);
  }
}
