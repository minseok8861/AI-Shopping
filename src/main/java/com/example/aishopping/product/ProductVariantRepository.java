package com.example.aishopping.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

  Optional<ProductVariant> findBySku(String sku);

  List<ProductVariant> findByProductId(Long productId);

  List<ProductVariant> findByProductIdAndColor(Long productId, String color);

  List<ProductVariant> findByColor(String color);

  List<ProductVariant> findBySize(String size);
}
