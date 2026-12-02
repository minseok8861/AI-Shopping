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
@Table(name="product_variant", uniqueConstraints={
    @UniqueConstraint(name="uq_variant_sku",columnNames="sku"),
    @UniqueConstraint(name="uq_variant_option",columnNames={"product_id","color","size_unit","size"})})
public class ProductVariant {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="product_id",nullable=false)
  private Product product;
  @Column(nullable=false,length=40) private String sku;
  @Column(name="display_name",nullable=false,length=200) private String displayName;
  @Column(nullable=false,length=20) private String color;
  @Column(nullable=false,length=10) private String size;
  @Column(name="size_unit",nullable=false,length=10) private String sizeUnit;
  @Column(name="stock_quantity",nullable=false) private Integer stockQuantity;
  @Column(name="image_key",nullable=false,length=64) private String imageKey;
  @Column(name="image_url",columnDefinition="text") private String imageUrl;
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name="image_sha256",nullable=false,length=64,columnDefinition="char(64)") private String imageSha256;
  @JdbcTypeCode(SqlTypes.JSON) @Column(name="visual_metadata",nullable=false,columnDefinition="jsonb")
  private Map<String,Object> visualMetadata=new LinkedHashMap<>();
  @Column(name="created_at",nullable=false,updatable=false) private OffsetDateTime createdAt;
  @Column(name="updated_at",nullable=false) private OffsetDateTime updatedAt;
  @PrePersist void onCreate(){createdAt=updatedAt=OffsetDateTime.now();}
  @PreUpdate void onUpdate(){updatedAt=OffsetDateTime.now();}
}
