package com.example.aishopping.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

  Optional<Product> findByProductCode(String productCode);

  List<Product> findByProductNameContaining(String keyword);

  List<Product> findByCategory(String category);

  List<Product> findByGender(String gender);

  List<Product> findDistinctByVariantsColor(String color);

  List<Product> findDistinctByVariantsSize(String size);

  @Query(
      value =
          """
          SELECT p FROM Product p
          WHERE (
              :gender IS NULL
              OR :gender = ''
              OR p.gender = :gender
              OR (:gender IN ('MEN', 'WOMEN') AND p.gender = 'UNISEX')
          )
          AND (:category IS NULL OR :category = '' OR p.category = :category)
          AND (:subCategory IS NULL OR :subCategory = '' OR p.subCategory = :subCategory)
          AND (:fit IS NULL OR :fit = '' OR p.fit = :fit)
          AND (:pattern IS NULL OR :pattern = '' OR p.pattern = :pattern)
          AND (:length IS NULL OR :length = '' OR p.length = :length)
          AND (:sleeveLength IS NULL OR :sleeveLength = '' OR p.sleeveLength = :sleeveLength)
          AND (:neckline IS NULL OR :neckline = '' OR p.neckline = :neckline)
          AND (:minPrice IS NULL OR p.price >= :minPrice)
          AND (:maxPrice IS NULL OR p.price <= :maxPrice)
          AND (
              :keyword IS NULL
              OR :keyword = ''
              OR LOWER(p.productName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
          )
          AND (
              (
                  (:color IS NULL OR :color = '')
                  AND (:size IS NULL OR :size = '')
                  AND (:inStock IS NULL OR :inStock = false)
              )
              OR EXISTS (
                  SELECT 1 FROM ProductVariant v
                  WHERE v.product = p
                    AND (:color IS NULL OR :color = '' OR v.color = :color)
                    AND (:size IS NULL OR :size = '' OR v.size = :size)
                    AND (:inStock IS NULL OR :inStock = false OR v.stockQuantity > 0)
              )
          )
          """,
      countQuery =
          """
          SELECT COUNT(p) FROM Product p
          WHERE (
              :gender IS NULL
              OR :gender = ''
              OR p.gender = :gender
              OR (:gender IN ('MEN', 'WOMEN') AND p.gender = 'UNISEX')
          )
          AND (:category IS NULL OR :category = '' OR p.category = :category)
          AND (:subCategory IS NULL OR :subCategory = '' OR p.subCategory = :subCategory)
          AND (:fit IS NULL OR :fit = '' OR p.fit = :fit)
          AND (:pattern IS NULL OR :pattern = '' OR p.pattern = :pattern)
          AND (:length IS NULL OR :length = '' OR p.length = :length)
          AND (:sleeveLength IS NULL OR :sleeveLength = '' OR p.sleeveLength = :sleeveLength)
          AND (:neckline IS NULL OR :neckline = '' OR p.neckline = :neckline)
          AND (:minPrice IS NULL OR p.price >= :minPrice)
          AND (:maxPrice IS NULL OR p.price <= :maxPrice)
          AND (
              :keyword IS NULL
              OR :keyword = ''
              OR LOWER(p.productName) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%'))
          )
          AND (
              (
                  (:color IS NULL OR :color = '')
                  AND (:size IS NULL OR :size = '')
                  AND (:inStock IS NULL OR :inStock = false)
              )
              OR EXISTS (
                  SELECT 1 FROM ProductVariant v
                  WHERE v.product = p
                    AND (:color IS NULL OR :color = '' OR v.color = :color)
                    AND (:size IS NULL OR :size = '' OR v.size = :size)
                    AND (:inStock IS NULL OR :inStock = false OR v.stockQuantity > 0)
              )
          )
          """)
  Page<Product> findByFilters(
      @Param("gender") String gender,
      @Param("category") String category,
      @Param("subCategory") String subCategory,
      @Param("fit") String fit,
      @Param("pattern") String pattern,
      @Param("length") String length,
      @Param("sleeveLength") String sleeveLength,
      @Param("neckline") String neckline,
      @Param("minPrice") Integer minPrice,
      @Param("maxPrice") Integer maxPrice,
      @Param("color") String color,
      @Param("size") String size,
      @Param("inStock") Boolean inStock,
      @Param("keyword") String keyword,
      Pageable pageable);
}
