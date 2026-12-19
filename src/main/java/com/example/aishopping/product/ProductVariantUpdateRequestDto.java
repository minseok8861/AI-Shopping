package com.example.aishopping.product;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;

@Getter
@Setter
@NoArgsConstructor
public class ProductVariantUpdateRequestDto {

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
}
