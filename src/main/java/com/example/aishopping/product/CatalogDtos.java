package com.example.aishopping.product;

import java.util.List;
import java.util.Map;

public final class CatalogDtos {
  private CatalogDtos(){}
  public record Option(Long variantId,String sku,String size,String sizeUnit,Integer stockQuantity){}
  public record Detail(Long id,String productCode,String productName,String category,String subCategory,
      String gender,Integer price,String currency,String pattern,String fit,String length,
      String sleeveLength,String neckline,Map<String,Object> aiMetadata,List<ProductResponseDto> colors){}
  public record Filter(String gender,String category,String color,String size,String sizeUnit,
      Integer minPrice,Integer maxPrice,String keyword,String subCategory,String fit,String pattern,
      boolean inStockOnly) {
    public static Filter empty(){return new Filter(null,null,null,null,null,null,null,null,null,null,null,true);}
  }
}
