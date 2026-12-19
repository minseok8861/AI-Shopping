package com.example.aishopping.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

  Optional<ProductVariant> findBySku(String sku);

  List<ProductVariant> findByProductId(Long productId);

  List<ProductVariant> findByProductIdAndColor(Long productId, String color);

  List<ProductVariant> findByColor(String color);

  List<ProductVariant> findBySize(String size);

  boolean existsBySku(String sku);

  boolean existsBySkuAndIdNot(String sku, Long id);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE ProductVariant v SET v.stockQuantity = :stockQuantity WHERE v.id = :id")
  int updateStockQuantity(@Param("id") Long id, @Param("stockQuantity") Integer stockQuantity);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      UPDATE ProductVariant v
      SET v.stockQuantity = v.stockQuantity + :delta
      WHERE v.id = :id AND v.stockQuantity + :delta >= 0
      """)
  int adjustStockQuantity(@Param("id") Long id, @Param("delta") Integer delta);
}
