package com.example.aishopping.product;

import java.util.Collections;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tools.jackson.databind.JsonNode;

@Getter
@Setter
@NoArgsConstructor
public class ProductResponseDto {

  private Long id;
  private String productCode;
  private String productName;
  private String gender;
  private String category;
  private String subCategory;
  private Integer price;
  private String currency;
  private String pattern;
  private String fit;
  private String length;
  private String sleeveLength;
  private String neckline;
  private JsonNode aiMetadata;
  private Long salesCount;

  private String displayName;
  private String color;
  private String size;
  private Integer stockQuantity;
  private String imageUrl;

  private List<VariantDto> variants;

  public static ProductResponseDto from(Product product) {
    ProductResponseDto dto = new ProductResponseDto();
    dto.setId(product.getId());
    dto.setProductCode(product.getProductCode());
    dto.setProductName(product.getProductName());
    dto.setGender(product.getGender());
    dto.setCategory(product.getCategory());
    dto.setSubCategory(product.getSubCategory());
    dto.setPrice(product.getPrice());
    dto.setCurrency(product.getCurrency());
    dto.setPattern(product.getPattern());
    dto.setFit(product.getFit());
    dto.setLength(product.getLength());
    dto.setSleeveLength(product.getSleeveLength());
    dto.setNeckline(product.getNeckline());
    dto.setAiMetadata(product.getAiMetadata());
    dto.setSalesCount(product.getSalesCount());

    List<ProductVariant> variantEntities =
        product.getVariants() != null ? product.getVariants() : Collections.emptyList();

    List<VariantDto> variantDtos = variantEntities.stream().map(VariantDto::from).toList();
    dto.setVariants(variantDtos);

    if (!variantEntities.isEmpty()) {
      ProductVariant primary = variantEntities.get(0);
      dto.setDisplayName(primary.getDisplayName());
      dto.setColor(primary.getColor());
      dto.setSize(primary.getSize());
      dto.setStockQuantity(primary.getStockQuantity());
      dto.setImageUrl(primary.getImageUrl());
    }

    return dto;
  }

  @Getter
  @Setter
  @NoArgsConstructor
  public static class VariantDto {
    private Long id;
    private String sku;
    private String displayName;
    private String color;
    private String size;
    private String sizeUnit;
    private Integer stockQuantity;
    private String imageKey;
    private String imageUrl;
    private JsonNode visualMetadata;

    public static VariantDto from(ProductVariant variant) {
      VariantDto dto = new VariantDto();
      dto.setId(variant.getId());
      dto.setSku(variant.getSku());
      dto.setDisplayName(variant.getDisplayName());
      dto.setColor(variant.getColor());
      dto.setSize(variant.getSize());
      dto.setSizeUnit(variant.getSizeUnit());
      dto.setStockQuantity(variant.getStockQuantity());
      dto.setImageKey(variant.getImageKey());
      dto.setImageUrl(variant.getImageUrl());
      dto.setVisualMetadata(variant.getVisualMetadata());
      return dto;
    }
  }
}
