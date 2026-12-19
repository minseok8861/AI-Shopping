package com.example.aishopping.product;

import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProductVariantStockRequestDto {
  @PositiveOrZero(message = "재고 수량은 0개 이상이어야 합니다.")
  private Integer stockQuantity;

  private Integer delta;
}
