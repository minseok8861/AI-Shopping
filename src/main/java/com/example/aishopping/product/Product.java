package com.example.aishopping.product;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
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
@Table(name = "product")
@NoArgsConstructor
public class Product {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "product_code", length = 32, nullable = false, unique = true)
  private String productCode;

  @Column(name = "product_name", length = 200, nullable = false)
  private String productName;

  @Column(name = "category", length = 20, nullable = false)
  private String category;

  @Column(name = "sub_category", length = 50, nullable = false)
  private String subCategory;

  @Column(name = "gender", length = 10, nullable = false)
  private String gender;

  @Column(name = "price", nullable = false)
  private Integer price;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "currency", columnDefinition = "CHAR(3)", length = 3, nullable = false)
  private String currency = "KRW";

  @Column(name = "pattern", length = 20, nullable = false)
  private String pattern;

  @Column(name = "fit", length = 20)
  private String fit;

  @Column(name = "length", length = 20)
  private String length;

  @Column(name = "sleeve_length", length = 20)
  private String sleeveLength;

  @Column(name = "neckline", length = 30)
  private String neckline;

  @Column(name = "sales_count", nullable = false)
  private Long salesCount = 0L;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "ai_metadata", columnDefinition = "jsonb", nullable = false)
  private JsonNode aiMetadata = JsonNodeFactory.instance.objectNode();

  @Column(name = "created_at", nullable = false, updatable = false)
  private OffsetDateTime createdAt;

  @Column(name = "updated_at", nullable = false)
  private OffsetDateTime updatedAt;

  @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
  private List<ProductVariant> variants = new ArrayList<>();

  @PrePersist
  protected void onCreate() {
    OffsetDateTime now = OffsetDateTime.now();
    if (this.currency == null) {
      this.currency = "KRW";
    }
    if (this.aiMetadata == null) {
      this.aiMetadata = JsonNodeFactory.instance.objectNode();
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
