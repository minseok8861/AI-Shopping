package com.example.aishopping.product;

import java.util.List;

public record ProductFilterOptionsResponseDto(
    List<String> genders,
    List<String> categories,
    List<String> subCategories,
    List<String> fits,
    List<String> patterns,
    List<String> lengths,
    List<String> sleeveLengths,
    List<String> necklines,
    List<String> colors,
    List<String> sizes,
    Integer minPrice,
    Integer maxPrice) {}
