package com.example.aishopping.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

@Getter
@Setter
@NoArgsConstructor
public class ProductVariantRequestDto {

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
            : normalizedColor + " " + product.getProductName());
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
