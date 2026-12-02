package com.example.aishopping.product;

import jakarta.validation.constraints.*;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

@Getter
@Setter
@NoArgsConstructor
public class ProductRequestDto {

  // --- product 테이블 필드 ---
  @Size(max = 32, message = "상품 코드는 32자 이하여야 합니다.")
  private String productCode;

  @NotBlank(message = "상품 이름은 필수입니다.")
  @Size(max = 200, message = "상품 이름은 200자 이하여야 합니다.")
  private String productName;

  @NotBlank(message = "상품 카테고리는 필수입니다.")
  @Size(max = 20, message = "카테고리는 20자 이하여야 합니다.")
  private String category;

  @Size(max = 50, message = "세부 카테고리는 50자 이하여야 합니다.")
  private String subCategory;

  @NotBlank(message = "성별은 필수입니다.")
  @Size(max = 10, message = "성별은 10자 이하여야 합니다.")
  private String gender;

  @NotNull(message = "가격은 필수입니다.")
  @Positive(message = "가격은 0보다 커야 합니다.")
  private Integer price;

  @Size(min = 3, max = 3, message = "통화 코드는 3자리여야 합니다.")
  private String currency;

  @Size(max = 20, message = "패턴은 20자 이하여야 합니다.")
  private String pattern;

  @Size(max = 20)
  private String fit;

  @Size(max = 20)
  private String length;

  @Size(max = 20)
  private String sleeveLength;

  @Size(max = 30)
  private String neckline;

  private JsonNode aiMetadata;

  // --- product_variant 테이블 필드 ---
  @Size(max = 40, message = "SKU는 40자 이하여야 합니다.")
  private String sku;

  @Size(max = 200, message = "옵션 표시명은 200자 이하여야 합니다.")
  private String displayName;

  @NotBlank(message = "색상은 필수입니다.")
  @Size(max = 20, message = "색상은 20자 이하여야 합니다.")
  private String color;

  @NotBlank(message = "사이즈는 필수입니다.")
  @Size(max = 10, message = "사이즈는 10자 이하여야 합니다.")
  private String size;

  @Size(max = 10, message = "사이즈 단위는 10자 이하여야 합니다.")
  private String sizeUnit;

  @NotNull(message = "재고 수량은 필수입니다.")
  @PositiveOrZero(message = "재고 수량은 0개 이상이어야 합니다.")
  private Integer stockQuantity;

  @Size(max = 64, message = "이미지 키는 64자 이하여야 합니다.")
  private String imageKey;

  @NotBlank(message = "이미지 URL은 필수입니다.")
  private String imageUrl;

  @Size(min = 64, max = 64, message = "SHA-256 해시는 64자여야 합니다.")
  private String imageSha256;

  private JsonNode visualMetadata;

  public Product toProduct() {
    Product product = new Product();
    String randomSuffix =
        UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();

    product.setProductCode(
        hasText(this.productCode) ? this.productCode.trim().toUpperCase() : "PRD-" + randomSuffix);
    product.setProductName(this.productName.trim());
    product.setCategory(this.category.trim().toUpperCase());
    product.setSubCategory(
        hasText(this.subCategory) ? this.subCategory.trim().toUpperCase() : "GENERAL");
    product.setGender(this.gender.trim().toUpperCase());
    product.setPrice(this.price);
    product.setCurrency(hasText(this.currency) ? this.currency.trim().toUpperCase() : "KRW");
    product.setPattern(hasText(this.pattern) ? this.pattern.trim().toUpperCase() : "SOLID");
    product.setFit(hasText(this.fit) ? this.fit.trim().toUpperCase() : null);
    product.setLength(hasText(this.length) ? this.length.trim().toUpperCase() : null);
    product.setSleeveLength(
        hasText(this.sleeveLength) ? this.sleeveLength.trim().toUpperCase() : null);
    product.setNeckline(hasText(this.neckline) ? this.neckline.trim().toUpperCase() : null);
    product.setAiMetadata(
        this.aiMetadata != null ? this.aiMetadata : JsonNodeFactory.instance.objectNode());
    return product;
  }

  public ProductVariant toVariant(Product product) {
    ProductVariant variant = new ProductVariant();
    String randomSuffix =
        UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    String normalizedColor = this.color.trim().toUpperCase();
    String normalizedSize = this.size.trim().toUpperCase();

    variant.setProduct(product);
    variant.setSku(hasText(this.sku) ? this.sku.trim().toUpperCase() : "SKU-" + randomSuffix);
    variant.setDisplayName(
        hasText(this.displayName)
            ? this.displayName.trim()
            : normalizedColor + " " + this.productName.trim());
    variant.setColor(normalizedColor);
    variant.setSize(normalizedSize);
    variant.setSizeUnit(
        hasText(this.sizeUnit)
            ? this.sizeUnit.trim().toUpperCase()
            : (normalizedSize.matches("\\d+") ? "MM" : "ALPHA"));
    variant.setStockQuantity(this.stockQuantity);
    variant.setImageKey(
        hasText(this.imageKey) ? this.imageKey.trim().toUpperCase() : "IMG-" + randomSuffix);
    variant.setImageUrl(this.imageUrl.trim());
    variant.setImageSha256(
        hasText(this.imageSha256) ? this.imageSha256.trim().toLowerCase() : "0".repeat(64));
    variant.setVisualMetadata(
        this.visualMetadata != null ? this.visualMetadata : JsonNodeFactory.instance.objectNode());
    return variant;
  }

  private boolean hasText(String value) {
    return value != null && !value.trim().isEmpty();
  }
}
