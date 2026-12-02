package com.example.aishopping.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

public interface ProductVariantRepository extends JpaRepository<ProductVariant,Long>,JpaSpecificationExecutor<ProductVariant> {
  Optional<ProductVariant> findBySku(String sku);
  @EntityGraph(attributePaths="product") List<ProductVariant> findAll(Specification<ProductVariant> spec);
  @EntityGraph(attributePaths="product") List<ProductVariant> findByProduct_IdOrderByIdAsc(Long productId);
}
