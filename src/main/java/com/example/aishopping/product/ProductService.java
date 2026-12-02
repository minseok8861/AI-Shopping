package com.example.aishopping.product;

import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Service
public class ProductService {

  private final ProductRepository productRepository;
  private final ProductVariantRepository productVariantRepository;

  protected Product findProduct(Long id) {
    return productRepository
        .findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."));
  }

  private Sort resolveSort(String sort) {
    return switch (sort) {
      case "priceAsc" -> Sort.by(Sort.Direction.ASC, "price");
      case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price");
      case "latest" -> Sort.by(Sort.Direction.DESC, "id");
      default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 정렬입니다.");
    };
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProducts() {
    return productRepository.findAll().stream().map(ProductResponseDto::from).toList();
  }

  @Transactional(readOnly = true)
  public ProductResponseDto getProduct(Long id) {
    return ProductResponseDto.from(findProduct(id));
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> searchProduct(String keyword) {
    return productRepository.findByProductNameContaining(keyword).stream()
        .map(ProductResponseDto::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProductsByCategory(String category) {
    return productRepository.findByCategory(category).stream()
        .map(ProductResponseDto::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProductsByGender(String gender) {
    return productRepository.findByGender(gender).stream().map(ProductResponseDto::from).toList();
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProductsByColor(String color) {
    return productRepository.findDistinctByVariantsColor(color).stream()
        .map(ProductResponseDto::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProductsBySize(String size) {
    return productRepository.findDistinctByVariantsSize(size).stream()
        .map(ProductResponseDto::from)
        .toList();
  }

  @Transactional
  public ProductResponseDto createProduct(ProductRequestDto dto) {
    validateProductCode(dto.getProductCode(), null);
    if (dto.getVariants() != null && !dto.getVariants().isEmpty()) {
      validateVariants(dto, null);
    }
    Product savedProduct = productRepository.save(dto.toProduct());
    if (dto.getVariants() != null && !dto.getVariants().isEmpty()) {
      for (VariantRequestDto option : dto.getVariants()) {
        ProductVariant savedVariant = productVariantRepository.save(dto.toVariant(savedProduct, option));
        savedProduct.getVariants().add(savedVariant);
      }
    } else {
      ProductVariant savedVariant = productVariantRepository.save(dto.toVariant(savedProduct));
      savedProduct.getVariants().add(savedVariant);
    }
    return ProductResponseDto.from(savedProduct);
  }

  @Transactional
  public ProductResponseDto updateProduct(Long id, ProductRequestDto dto) {
    Product product = findProduct(id);

    // 1. 공통 상품(product) 필드 수정
    product.setProductName(dto.getProductName().trim());
    product.setGender(dto.getGender().trim().toUpperCase());
    product.setCategory(dto.getCategory().trim().toUpperCase());
    product.setPrice(dto.getPrice());

    if (hasText(dto.getSubCategory())) {
      product.setSubCategory(dto.getSubCategory().trim().toUpperCase());
    }
    if (hasText(dto.getPattern())) {
      product.setPattern(dto.getPattern().trim().toUpperCase());
    }
    if (dto.getFit() != null) {
      product.setFit(hasText(dto.getFit()) ? dto.getFit().trim().toUpperCase() : null);
    }
    if (dto.getLength() != null) {
      product.setLength(hasText(dto.getLength()) ? dto.getLength().trim().toUpperCase() : null);
    }
    if (dto.getSleeveLength() != null) {
      product.setSleeveLength(
          hasText(dto.getSleeveLength()) ? dto.getSleeveLength().trim().toUpperCase() : null);
    }
    if (dto.getNeckline() != null) {
      product.setNeckline(
          hasText(dto.getNeckline()) ? dto.getNeckline().trim().toUpperCase() : null);
    }
    if (dto.getAiMetadata() != null) {
      product.setAiMetadata(dto.getAiMetadata());
    }

    if (dto.getVariants() != null && !dto.getVariants().isEmpty()) {
      validateVariants(dto, id);
      replaceVariants(product, dto);
      return ProductResponseDto.from(productRepository.save(product));
    }

    // 2. 옵션(product_variant) 필드 수정 (SKU가 지정되면 해당 옵션, 없으면 첫 번째 옵션 수정)
    List<ProductVariant> variants = product.getVariants();
    ProductVariant targetVariant = null;

    if (hasText(dto.getSku())) {
      String targetSku = dto.getSku().trim().toUpperCase();
      targetVariant =
          variants.stream()
              .filter(v -> v.getSku().equalsIgnoreCase(targetSku))
              .findFirst()
              .orElse(null);
    } else if (!variants.isEmpty()) {
      targetVariant = variants.get(0);
    }

    if (targetVariant != null) {
      String normalizedColor = dto.getColor().trim().toUpperCase();
      String normalizedSize = dto.getSize().trim().toUpperCase();

      targetVariant.setColor(normalizedColor);
      targetVariant.setSize(normalizedSize);
      targetVariant.setSizeUnit(
          hasText(dto.getSizeUnit())
              ? dto.getSizeUnit().trim().toUpperCase()
              : (normalizedSize.matches("\\d+") ? "MM" : "ALPHA"));
      targetVariant.setStockQuantity(dto.getStockQuantity());
      targetVariant.setImageUrl(dto.getImageUrl().trim());
      targetVariant.setDisplayName(
          hasText(dto.getDisplayName())
              ? dto.getDisplayName().trim()
              : normalizedColor + " " + product.getProductName());

      if (hasText(dto.getImageKey())) {
        targetVariant.setImageKey(dto.getImageKey().trim().toUpperCase());
      }
      if (hasText(dto.getImageSha256())) {
        targetVariant.setImageSha256(dto.getImageSha256().trim().toLowerCase());
      }
      if (dto.getVisualMetadata() != null) {
        targetVariant.setVisualMetadata(dto.getVisualMetadata());
      }
      productVariantRepository.save(targetVariant);
    } else {
      ProductVariant newVariant = productVariantRepository.save(dto.toVariant(product));
      variants.add(newVariant);
    }

    Product updatedProduct = productRepository.save(product);
    return ProductResponseDto.from(updatedProduct);
  }

  @Transactional
  public void deleteProduct(Long id) {
    Product product = findProduct(id);
    // DB 외래키 규칙이 ON DELETE RESTRICT이므로 자식 옵션(product_variant)을 먼저 삭제
    productVariantRepository.deleteAll(product.getVariants());
    productVariantRepository.flush();
    productRepository.delete(product);
  }

  @Transactional(readOnly = true)
  public Page<ProductResponseDto> getProductsByFilters(
      String gender,
      String category,
      String subCategory,
      String fit,
      String pattern,
      String length,
      String sleeveLength,
      String neckline,
      Integer minPrice,
      Integer maxPrice,
      String color,
      String size,
      Boolean inStock,
      String keyword,
      int page,
      int pageSize,
      String sort) {
    if (page < 0 || pageSize < 1 || pageSize > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 페이지 또는 페이지 크기입니다.");
    }
    if ((minPrice != null && minPrice < 0)
        || (maxPrice != null && maxPrice < 0)
        || (minPrice != null && maxPrice != null && minPrice > maxPrice)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 가격 범위입니다.");
    }

    Pageable pageable = PageRequest.of(page, pageSize, resolveSort(sort));
    String trimmedKeyword = hasText(keyword) ? keyword.trim() : null;

    return productRepository
        .findByFilters(
            normalizeUpper(gender),
            normalizeUpper(category),
            normalizeUpper(subCategory),
            normalizeUpper(fit),
            normalizeUpper(pattern),
            normalizeUpper(length),
            normalizeUpper(sleeveLength),
            normalizeUpper(neckline),
            minPrice,
            maxPrice,
            normalizeUpper(color),
            normalizeUpper(size),
            inStock,
            trimmedKeyword,
            pageable)
        .map(ProductResponseDto::from);
  }

  private String normalizeUpper(String value) {
    return hasText(value) ? value.trim().toUpperCase() : null;
  }

  @Transactional(readOnly = true)
  public List<ProductResponseDto> getProductsSorted(String sort) {
    return productRepository.findAll(resolveSort(sort)).stream()
        .map(ProductResponseDto::from)
        .toList();
  }

  @Transactional(readOnly = true)
  public Page<ProductResponseDto> getProductsPaged(int page, int size, String sort) {
    if (page < 0 || size < 1 || size > 100) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 페이지 또는 사이즈입니다.");
    }
    Pageable pageable = PageRequest.of(page, size, resolveSort(sort));
    return productRepository.findAll(pageable).map(ProductResponseDto::from);
  }

  private boolean hasText(String value) {
    return value != null && !value.trim().isEmpty();
  }

  private void validateProductCode(String productCode, Long currentId) {
    if (!hasText(productCode)) return;
    productRepository.findByProductCode(productCode.trim().toUpperCase()).ifPresent(existing -> {
      if (!Objects.equals(existing.getId(), currentId)) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 등록된 상품 코드입니다.");
      }
    });
  }

  private void validateVariants(ProductRequestDto dto, Long currentProductId) {
    Set<String> skus = new HashSet<>();
    Set<String> options = new HashSet<>();
    Map<String, VariantRequestDto> firstByColor = new HashMap<>();
    for (VariantRequestDto option : dto.getVariants()) {
      if (option == null || !hasText(option.sku()) || !hasText(option.color())
          || !hasText(option.size()) || !hasText(option.sizeUnit()) || option.stockQuantity() == null
          || option.stockQuantity() < 0 || !hasText(option.imageKey())
          || !hasText(option.imageSha256()) || option.visualMetadata() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상품 옵션 정보가 유효하지 않습니다.");
      }
      String sku = option.sku().trim().toUpperCase();
      String color = option.color().trim().toUpperCase();
      String size = option.size().trim().toUpperCase();
      String unit = option.sizeUnit().trim().toUpperCase();
      if (!skus.add(sku) || !options.add(color + "::" + unit + "::" + size)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "중복된 SKU 또는 색상·사이즈 옵션입니다.");
      }
      productVariantRepository.findBySku(sku).ifPresent(existing -> {
        if (!Objects.equals(existing.getProduct().getId(), currentProductId)) {
          throw new ResponseStatusException(HttpStatus.CONFLICT, "다른 상품에 등록된 SKU입니다: " + sku);
        }
      });
      VariantRequestDto prior = firstByColor.putIfAbsent(color, option);
      if (prior != null && (!prior.imageKey().equals(option.imageKey())
          || !Objects.equals(prior.imageUrl(), option.imageUrl())
          || !prior.imageSha256().equals(option.imageSha256())
          || !prior.visualMetadata().equals(option.visualMetadata()))) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "같은 색상의 옵션은 이미지와 관찰 메타데이터를 공유해야 합니다.");
      }
      boolean shoes = "SHOES".equalsIgnoreCase(dto.getCategory());
      if (shoes ? !"MM".equals(unit) || !size.matches("[1-9][0-9]{2}")
          : !"ALPHA".equals(unit)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상품 분류에 맞는 사이즈와 단위를 입력해주세요.");
      }
    }
  }

  private void replaceVariants(Product product, ProductRequestDto dto) {
    Map<String, ProductVariant> currentBySku = new HashMap<>();
    for (ProductVariant current : product.getVariants()) currentBySku.put(current.getSku(), current);
    Set<String> retainedSkus = new HashSet<>();
    for (VariantRequestDto option : dto.getVariants()) {
      String sku = option.sku().trim().toUpperCase();
      retainedSkus.add(sku);
      ProductVariant variant = currentBySku.get(sku);
      if (variant == null) {
        ProductVariant addedVariant = productVariantRepository.save(dto.toVariant(product, option));
        product.getVariants().add(addedVariant);
      } else {
        ProductVariant replacement = dto.toVariant(product, option);
        variant.setDisplayName(replacement.getDisplayName());
        variant.setColor(replacement.getColor());
        variant.setSize(replacement.getSize());
        variant.setSizeUnit(replacement.getSizeUnit());
        variant.setStockQuantity(replacement.getStockQuantity());
        variant.setImageKey(replacement.getImageKey());
        variant.setImageUrl(replacement.getImageUrl());
        variant.setImageSha256(replacement.getImageSha256());
        variant.setVisualMetadata(replacement.getVisualMetadata());
      }
    }
    List<ProductVariant> removed = product.getVariants().stream()
        .filter(variant -> !retainedSkus.contains(variant.getSku())).toList();
    productVariantRepository.deleteAll(removed);
    product.getVariants().removeAll(removed);
  }
}
