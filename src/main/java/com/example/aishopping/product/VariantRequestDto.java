package com.example.aishopping.product;

import jakarta.validation.constraints.*;
import java.util.Map;

public record VariantRequestDto(
    @NotBlank @Size(max=40) @Pattern(regexp="[A-Z0-9][A-Z0-9-]*") String sku,
    @NotBlank @Size(max=200) String displayName,
    @NotBlank @Size(max=20) @Pattern(regexp="[A-Z_]+") String color,
    @NotBlank @Size(max=10) String size,
    @NotBlank @Pattern(regexp="ALPHA|MM") String sizeUnit,
    @NotNull @PositiveOrZero Integer stockQuantity,
    @NotBlank @Size(max=64) String imageKey,
    @Pattern(regexp="https?://.+") String imageUrl,
    @NotBlank @Pattern(regexp="[a-f0-9]{64}") String imageSha256,
    @NotNull Map<String,Object> visualMetadata) {}
