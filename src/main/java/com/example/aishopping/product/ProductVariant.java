package com.example.aishopping.product;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

@Entity
@Getter
@Setter
@Table(
    name = "product_variant",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_product_variant_option",
          columnNames = {"product_id", "color", "size_unit", "size"})
    })
@NoArgsConstructor
public class ProductVariant {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "product_id", nullable = false)
  private Product product;

  @Column(name = "sku", length = 40, nullable = false, unique = true)
  private String sku;

  @Column(name = "display_name", length = 200, nullable = false)
  private String displayName;

  @Column(name = "color", length = 20, nullable = false)
  private String color;

  @Column(name = "size", length = 10, nullable = false)
  private String size;

  @Column(name = "size_unit", length = 10, nullable = false)
  private String sizeUnit;

  @Column(name = "stock_quantity", nullable = false)
  private Integer stockQuantity;

  @Column(name = "image_key", length = 64, nullable = false)
  private String imageKey;

  @Column(name = "image_url", columnDefinition = "TEXT")
  private String imageUrl;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "image_sha256", columnDefinition = "CHAR(64)", length = 64, nullable = false)
  private String imageSha256;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "visual_metadata", columnDefinition = "jsonb", nullable = false)
  private JsonNode visualMetadata = JsonNodeFactory.instance.objectNode();

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  @PrePersist
  protected void onCreate() {
    OffsetDateTime now = OffsetDateTime.now();
    if (this.visualMetadata == null) {
      this.visualMetadata = JsonNodeFactory.instance.objectNode();
    }
    if (this.createdAt == null) {
      this.createdAt = now;
    }
    if (this.updatedAt == null) {
      this.updatedAt = now;
    }
  }

  @PreUpdate
  protected void onUpdate() {
    this.updatedAt = OffsetDateTime.now();
  }
}
