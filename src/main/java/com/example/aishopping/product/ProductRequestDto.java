package com.example.aishopping.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

public record ProductRequestDto(
    @NotBlank @Size(max=32) @Pattern(regexp="PRD-[A-Z0-9-]+") String productCode,
    @NotBlank @Size(max=200) String productName,
    @NotBlank @Pattern(regexp="OUTER|TOP|BOTTOM|DRESS|SHOES") String category,
    @NotBlank @Size(max=50) String subCategory,
    @NotBlank @Pattern(regexp="MEN|WOMEN|UNISEX") String gender,
    @NotNull @Positive Integer price,
    @NotBlank @Pattern(regexp="KRW") String currency,
    @NotBlank @Pattern(regexp="SOLID|STRIPE|CHECK|GRAPHIC") String pattern,
    @Pattern(regexp="REGULAR|RELAXED|OVERSIZED|WIDE|SEMI_WIDE") String fit,
    @Pattern(regexp="CROPPED|REGULAR|LONG|MINI|FULL_LENGTH") String length,
    @Pattern(regexp="SHORT|LONG|SLEEVELESS") String sleeveLength,
    @Size(max=30) String neckline,
    @NotNull Map<String,Object> aiMetadata,
    @NotEmpty List<@NotNull @Valid VariantRequestDto> variants) {}
