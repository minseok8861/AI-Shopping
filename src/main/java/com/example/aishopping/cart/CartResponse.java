package com.example.aishopping.cart;

import com.example.aishopping.product.Product;
import com.example.aishopping.product.ProductVariant;
import java.util.ArrayList;
import java.util.List;

public record CartResponse(
    List<CartItemResponse> items, int totalQuantity, long totalAmount, boolean hasUnavailableItem) {

  public enum CartItemStatus {
    OK,
    INSUFFICIENT_STOCK,
    SOLD_OUT
  }

  public record CartItemResponse(
      Long cartItemId,
      Long productId,
      Long variantId,
      String productName,
      String sku,
      String color,
      String size,
      String sizeUnit,
      String displayName,
      String imageKey,
      String imageUrl,
      int unitPrice,
      String currency,
      int quantity,
      long lineTotal,
      int stockQuantity,
      CartItemStatus status) {}

  public static CartResponse empty() {
    return new CartResponse(List.of(), 0, 0L, false);
  }

  public static CartResponse from(List<CartItem> entities) {
    List<CartItemResponse> items = new ArrayList<>(entities.size());
    int totalQuantity = 0;
    long totalAmount = 0L;
    boolean hasUnavailableItem = false;

    for (CartItem entity : entities) {
      ProductVariant variant = entity.getVariant();
      Product product = variant.getProduct();

      int stock = variant.getStockQuantity() == null ? 0 : Math.max(variant.getStockQuantity(), 0);
      int unitPrice = product.getPrice() == null ? 0 : product.getPrice();
      String currency = product.getCurrency() == null ? "KRW" : product.getCurrency();
      int quantity = entity.getQuantity();
      long lineTotal = (long) unitPrice * quantity;

      CartItemStatus status;
      if (stock == 0) {
        status = CartItemStatus.SOLD_OUT;
      } else if (quantity > stock) {
        status = CartItemStatus.INSUFFICIENT_STOCK;
      } else {
        status = CartItemStatus.OK;
      }

      if (status != CartItemStatus.OK) {
        hasUnavailableItem = true;
      }

      totalQuantity += quantity;
      totalAmount += lineTotal;

      items.add(
          new CartItemResponse(
              entity.getId(),
              product.getId(),
              variant.getId(),
              product.getProductName(),
              variant.getSku(),
              variant.getColor(),
              variant.getSize(),
              variant.getSizeUnit(),
              variant.getDisplayName(),
              variant.getImageKey(),
              variant.getImageUrl(),
              unitPrice,
              currency,
              quantity,
              lineTotal,
              stock,
              status));
    }

    return new CartResponse(items, totalQuantity, totalAmount, hasUnavailableItem);
  }
}
