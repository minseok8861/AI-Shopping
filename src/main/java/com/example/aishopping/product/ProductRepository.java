package com.example.aishopping.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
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

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Product p SET p.salesCount = p.salesCount + :quantity WHERE p.id = :id")
  int incrementSalesCount(@Param("id") Long id, @Param("quantity") long quantity);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
      """
      UPDATE Product p
      SET p.salesCount = p.salesCount - :quantity
      WHERE p.id = :id AND p.salesCount >= :quantity
      """)
  int decrementSalesCount(@Param("id") Long id, @Param("quantity") long quantity);

  @Query(
      "SELECT DISTINCT p.gender FROM Product p WHERE p.gender IS NOT NULL AND p.gender <> '' ORDER BY p.gender")
  List<String> findDistinctGenders();

  @Query(
      "SELECT DISTINCT p.category FROM Product p WHERE p.category IS NOT NULL AND p.category <> '' ORDER BY p.category")
  List<String> findDistinctCategories();

  @Query(
      "SELECT DISTINCT p.subCategory FROM Product p WHERE p.subCategory IS NOT NULL AND p.subCategory <> '' ORDER BY p.subCategory")
  List<String> findDistinctSubCategories();

  @Query(
      "SELECT DISTINCT p.fit FROM Product p WHERE p.fit IS NOT NULL AND p.fit <> '' ORDER BY p.fit")
  List<String> findDistinctFits();

  @Query(
      "SELECT DISTINCT p.pattern FROM Product p WHERE p.pattern IS NOT NULL AND p.pattern <> '' ORDER BY p.pattern")
  List<String> findDistinctPatterns();

  @Query(
      "SELECT DISTINCT p.length FROM Product p WHERE p.length IS NOT NULL AND p.length <> '' ORDER BY p.length")
  List<String> findDistinctLengths();

  @Query(
      "SELECT DISTINCT p.sleeveLength FROM Product p WHERE p.sleeveLength IS NOT NULL AND p.sleeveLength <> '' ORDER BY p.sleeveLength")
  List<String> findDistinctSleeveLengths();

  @Query(
      "SELECT DISTINCT p.neckline FROM Product p WHERE p.neckline IS NOT NULL AND p.neckline <> '' ORDER BY p.neckline")
  List<String> findDistinctNecklines();

  @Query(
      "SELECT DISTINCT v.color FROM ProductVariant v WHERE v.color IS NOT NULL AND v.color <> '' ORDER BY v.color")
  List<String> findDistinctColors();

  @Query(
      "SELECT DISTINCT v.size FROM ProductVariant v WHERE v.size IS NOT NULL AND v.size <> '' ORDER BY v.size")
  List<String> findDistinctSizes();

  @Query("SELECT MIN(p.price) FROM Product p")
  Integer findMinPrice();

  @Query("SELECT MAX(p.price) FROM Product p")
  Integer findMaxPrice();
}
