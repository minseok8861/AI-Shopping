package com.example.aishopping.product;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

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

  // Bulk catalog registration is additive; the original single-option request stays supported.
  @Valid
  private List<@NotNull @Valid VariantRequestDto> variants;

  // --- product_variant 테이블 필드 ---
  @Size(max = 40, message = "SKU는 40자 이하여야 합니다.")
  private String sku;

  @Size(max = 200, message = "옵션 표시명은 200자 이하여야 합니다.")
  private String displayName;

  @Size(max = 20, message = "색상은 20자 이하여야 합니다.")
  private String color;

  @Size(max = 10, message = "사이즈는 10자 이하여야 합니다.")
  private String size;

  @Size(max = 10, message = "사이즈 단위는 10자 이하여야 합니다.")
  private String sizeUnit;

  @PositiveOrZero(message = "재고 수량은 0개 이상이어야 합니다.")
  private Integer stockQuantity;

  @Size(max = 64, message = "이미지 키는 64자 이하여야 합니다.")
  private String imageKey;

  private String imageUrl;

  @Size(min = 64, max = 64, message = "SHA-256 해시는 64자여야 합니다.")
  private String imageSha256;

  private JsonNode visualMetadata;

  @AssertTrue(message = "옵션 목록 또는 색상·사이즈·재고·이미지를 입력해야 합니다.")
  public boolean isVariantInputValid() {
    return variants != null && !variants.isEmpty()
        || hasText(color) && hasText(size) && stockQuantity != null && hasText(imageUrl);
  }

  public ProductRequestDto(
      String productCode,
      String productName,
      String category,
      String subCategory,
      String gender,
      Integer price,
      String currency,
      String pattern,
      String fit,
      String length,
      String sleeveLength,
      String neckline,
      Map<String, Object> aiMetadata,
      List<VariantRequestDto> variants) {
    this.productCode = productCode;
    this.productName = productName;
    this.category = category;
    this.subCategory = subCategory;
    this.gender = gender;
    this.price = price;
    this.currency = currency;
    this.pattern = pattern;
    this.fit = fit;
    this.length = length;
    this.sleeveLength = sleeveLength;
    this.neckline = neckline;
    this.aiMetadata = toJsonNode(aiMetadata);
    this.variants = variants;
  }

  public ProductRequestDto(
      String productCode, String productName, String category, String subCategory, String gender,
      Integer price, String currency, String pattern, String fit, String length, String sleeveLength,
      String neckline, JsonNode aiMetadata, List<VariantRequestDto> variants) {
    this(productCode, productName, category, subCategory, gender, price, currency, pattern, fit,
        length, sleeveLength, neckline, Map.of(), variants);
    this.aiMetadata = aiMetadata != null ? aiMetadata : JsonNodeFactory.instance.objectNode();
  }

  // Record-style accessors keep existing catalog import and regression callers source-compatible.
  public String productCode() { return productCode; }
  public String productName() { return productName; }
  public String category() { return category; }
  public String subCategory() { return subCategory; }
  public String gender() { return gender; }
  public Integer price() { return price; }
  public String currency() { return currency; }
  public String pattern() { return pattern; }
  public String fit() { return fit; }
  public String length() { return length; }
  public String sleeveLength() { return sleeveLength; }
  public String neckline() { return neckline; }
  public JsonNode aiMetadata() { return aiMetadata; }
  public List<VariantRequestDto> variants() { return variants; }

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

  public ProductVariant toVariant(Product product, VariantRequestDto option) {
    ProductVariant variant = new ProductVariant();
    variant.setProduct(product);
    variant.setSku(option.sku().trim().toUpperCase());
    variant.setDisplayName(option.displayName().trim());
    variant.setColor(option.color().trim().toUpperCase());
    variant.setSize(option.size().trim().toUpperCase());
    variant.setSizeUnit(option.sizeUnit().trim().toUpperCase());
    variant.setStockQuantity(option.stockQuantity());
    variant.setImageKey(option.imageKey().trim().toUpperCase());
    variant.setImageUrl(option.imageUrl());
    variant.setImageSha256(option.imageSha256().trim().toLowerCase());
    variant.setVisualMetadata(toJsonNode(option.visualMetadata()));
    return variant;
  }

  private static JsonNode toJsonNode(Object value) {
    if (value == null) return JsonNodeFactory.instance.objectNode();
    if (value instanceof JsonNode node) return node;
    if (value instanceof Map<?, ?> map) {
      ObjectNode object = JsonNodeFactory.instance.objectNode();
      map.forEach((key, child) -> object.set(String.valueOf(key), toJsonNode(child)));
      return object;
    }
    if (value instanceof Collection<?> values) {
      ArrayNode array = JsonNodeFactory.instance.arrayNode();
      values.forEach(child -> array.add(toJsonNode(child)));
      return array;
    }
    if (value instanceof String text) return JsonNodeFactory.instance.textNode(text);
    if (value instanceof Integer number) return JsonNodeFactory.instance.numberNode(number);
    if (value instanceof Long number) return JsonNodeFactory.instance.numberNode(number);
    if (value instanceof Double number) return JsonNodeFactory.instance.numberNode(number);
    if (value instanceof Boolean flag) return JsonNodeFactory.instance.booleanNode(flag);
    return JsonNodeFactory.instance.textNode(String.valueOf(value));
  }

  private boolean hasText(String value) {
    return value != null && !value.trim().isEmpty();
  }
}
