package com.example.aishopping.product;

import java.util.List;
import java.util.Map;

/** One card / AI candidate per product and color, not per size. id is product.id. */
public record ProductResponseDto(
    Long id,String productCode,String candidateKey,String productName,
    String category,String subCategory,String gender,String color,Integer price,String currency,
    String pattern,String fit,String length,String sleeveLength,String neckline,
    String imageKey,String imageUrl,List<String> availableSizes,
    List<CatalogDtos.Option> options,Map<String,Object> aiMetadata,Map<String,Object> visualMetadata) {}
