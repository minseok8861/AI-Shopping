package com.example.aishopping.product;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity @Getter @Setter @NoArgsConstructor
@Table(name = "product", uniqueConstraints = @UniqueConstraint(name="uq_product_code", columnNames="product_code"))
public class Product {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @Column(name="product_code", nullable=false, length=32) private String productCode;
  @Column(name="product_name", nullable=false, length=200) private String productName;
  @Column(nullable=false, length=20) private String category;
  @Column(name="sub_category", nullable=false, length=50) private String subCategory;
  @Column(nullable=false, length=10) private String gender;
  @Column(nullable=false) private Integer price;
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable=false, length=3, columnDefinition="char(3)") private String currency="KRW";
  @Column(nullable=false, length=20) private String pattern;
  @Column(length=20) private String fit;
  @Column(length=20) private String length;
  @Column(name="sleeve_length", length=20) private String sleeveLength;
  @Column(length=30) private String neckline;
  @JdbcTypeCode(SqlTypes.JSON) @Column(name="ai_metadata", nullable=false, columnDefinition="jsonb")
  private Map<String,Object> aiMetadata=new LinkedHashMap<>();
  @Column(name="created_at", nullable=false, updatable=false) private OffsetDateTime createdAt;
  @Column(name="updated_at", nullable=false) private OffsetDateTime updatedAt;
  @PrePersist void onCreate(){createdAt=updatedAt=OffsetDateTime.now();}
  @PreUpdate void onUpdate(){updatedAt=OffsetDateTime.now();}
}
