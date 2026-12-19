package com.example.aishopping.product;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
      case "priceAsc" ->
          Sort.by(Sort.Direction.ASC, "price").and(Sort.by(Sort.Direction.ASC, "id"));
      case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price", "id");
      case "latest" -> Sort.by(Sort.Direction.DESC, "id");
      case "popular" -> Sort.by(Sort.Direction.DESC, "salesCount", "id");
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
    List<ProductVariantRequestDto> variantDtos;
    if (dto.hasVariants()) {
      variantDtos = dto.getVariants();
    } else if (dto.hasAllRequiredLegacyVariantFields()) {
      variantDtos = List.of(dto.toLegacyVariantDto());
    } else {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "옵션(variants) 목록 또는 color, size, stockQuantity, imageUrl 필드는 필수입니다.");
    }

    validateVariantList(variantDtos);

    Product product = dto.toProduct();
    if (productRepository.findByProductCode(product.getProductCode()).isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 존재하는 상품 코드입니다.");
    }

    Product savedProduct = productRepository.save(product);
    List<ProductVariant> variantsToSave =
        variantDtos.stream().map(v -> v.toVariant(savedProduct)).toList();
    List<ProductVariant> savedVariants = productVariantRepository.saveAll(variantsToSave);
    savedProduct.getVariants().addAll(savedVariants);

    return ProductResponseDto.from(savedProduct);
  }

  @Transactional
  public ProductResponseDto updateProduct(Long id, ProductRequestDto dto) {
    Product product = findProduct(id);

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
    if (dto.hasAnyLegacyVariantField()) {
      if (!dto.hasAllRequiredLegacyVariantFields()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "옵션을 함께 수정하려면 color, size, stockQuantity, imageUrl을 모두 입력해야 합니다.");
      }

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
    }

    Product updatedProduct = productRepository.save(product);
    return ProductResponseDto.from(updatedProduct);
  }

  @Transactional
  public void deleteProduct(Long id) {
    Product product = findProduct(id);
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

  @Transactional
  public ProductResponseDto addVariant(Long productId, ProductVariantRequestDto dto) {
    Product product = findProduct(productId);
    String normalizedColor = normalizeUpper(dto.getColor());
    String normalizedSize = normalizeUpper(dto.getSize());

    List<ProductVariant> currentVariants = product.getVariants();
    boolean duplicateOption =
        currentVariants.stream()
            .anyMatch(v ->
                normalizedColor.equalsIgnoreCase(v.getColor())
                    && normalizedSize.equalsIgnoreCase(v.getSize()));
    if (duplicateOption) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "이미 존재하는 옵션입니다: " + normalizedColor + " / " + normalizedSize);
    }

    if (hasText(dto.getSku())) {
      String normalizedSku = normalizeUpper(dto.getSku());
      if (productVariantRepository.existsBySku(normalizedSku)) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 존재하는 SKU입니다: " + normalizedSku);
      }
    }

    ProductVariant savedVariant = productVariantRepository.save(dto.toVariant(product));
    currentVariants.add(savedVariant);
    return ProductResponseDto.from(product);
  }

  private void validateVariantList(List<ProductVariantRequestDto> variantDtos) {
    Set<String> seenColorSizes = new HashSet<>();
    Set<String> seenSkus = new HashSet<>();

    for (ProductVariantRequestDto v : variantDtos) {
      String colorSizeKey = normalizeUpper(v.getColor()) + "|" + normalizeUpper(v.getSize());
      if (!seenColorSizes.add(colorSizeKey)) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "요청 내 중복된 색상/사이즈 옵션이 있습니다: " + colorSizeKey);
      }

      if (hasText(v.getSku())) {
        String normalizedSku = normalizeUpper(v.getSku());
        if (!seenSkus.add(normalizedSku)) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "요청 내 중복된 SKU가 있습니다: " + normalizedSku);
        }
        if (productVariantRepository.existsBySku(normalizedSku)) {
          throw new ResponseStatusException(
              HttpStatus.CONFLICT, "이미 존재하는 SKU입니다: " + normalizedSku);
        }
      }
    }
  }

  @Transactional
  public ProductResponseDto updateVariant(Long variantId, ProductVariantUpdateRequestDto dto) {
    ProductVariant variant = findVariant(variantId);
    Product product = variant.getProduct();
    String nextColor =
        dto.getColor() != null
            ? normalizeRequiredUpper(dto.getColor(), "색상은 비어 있을 수 없습니다.")
            : variant.getColor();
    String nextSize =
        dto.getSize() != null
            ? normalizeRequiredUpper(dto.getSize(), "사이즈는 비어 있을 수 없습니다.")
            : variant.getSize();

    if (dto.getColor() != null || dto.getSize() != null) {
      boolean duplicateOption =
          product.getVariants().stream()
              .anyMatch(v ->
                  !v.getId().equals(variant.getId())
                      && nextColor.equalsIgnoreCase(v.getColor())
                      && nextSize.equalsIgnoreCase(v.getSize()));
      if (duplicateOption) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "이미 존재하는 옵션입니다: " + nextColor + " / " + nextSize);
      }
      variant.setColor(nextColor);
      variant.setSize(nextSize);
    }

    if (dto.getSku() != null) {
      String nextSku = normalizeRequiredUpper(dto.getSku(), "SKU는 비어 있을 수 없습니다.");
      if (!nextSku.equalsIgnoreCase(variant.getSku())
          && productVariantRepository.existsBySkuAndIdNot(nextSku, variant.getId())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 존재하는 SKU입니다: " + nextSku);
      }
      variant.setSku(nextSku);
    }

    if (dto.getDisplayName() != null) {
      variant.setDisplayName(normalizeRequired(dto.getDisplayName(), "옵션 표시명은 비어 있을 수 없습니다."));
    }
    if (dto.getSizeUnit() != null) {
      variant.setSizeUnit(normalizeRequiredUpper(dto.getSizeUnit(), "사이즈 단위는 비어 있을 수 없습니다."));
    }
    if (dto.getStockQuantity() != null) {
      variant.setStockQuantity(dto.getStockQuantity());
    }
    if (dto.getImageKey() != null) {
      variant.setImageKey(normalizeRequiredUpper(dto.getImageKey(), "이미지 키는 비어 있을 수 없습니다."));
    }
    if (dto.getImageUrl() != null) {
      variant.setImageUrl(normalizeRequired(dto.getImageUrl(), "이미지 URL은 비어 있을 수 없습니다."));
    }
    if (dto.getImageSha256() != null) {
      variant.setImageSha256(
          normalizeRequired(dto.getImageSha256(), "SHA-256 해시는 비어 있을 수 없습니다.").toLowerCase());
    }
    if (dto.getVisualMetadata() != null) {
      variant.setVisualMetadata(dto.getVisualMetadata());
    }

    productVariantRepository.save(variant);
    return ProductResponseDto.from(product);
  }

  @Transactional
  public ProductResponseDto updateVariantStock(Long variantId, ProductVariantStockRequestDto dto) {
    boolean hasAbsolute = dto.getStockQuantity() != null;
    boolean hasDelta = dto.getDelta() != null;

    if (hasAbsolute == hasDelta) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "stockQuantity 또는 delta 중 하나만 입력해야 합니다.");
    }

    int updated =
        hasAbsolute
            ? productVariantRepository.updateStockQuantity(variantId, dto.getStockQuantity())
            : productVariantRepository.adjustStockQuantity(variantId, dto.getDelta());

    if (updated == 0) {
      if (!productVariantRepository.existsById(variantId)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품 옵션을 찾을 수 없습니다.");
      }
      throw new ResponseStatusException(HttpStatus.CONFLICT, "재고가 부족하여 차감할 수 없습니다.");
    }

    ProductVariant refreshed = findVariant(variantId);
    return ProductResponseDto.from(refreshed.getProduct());
  }

  @Transactional
  public ProductResponseDto deleteVariant(Long variantId) {
    ProductVariant variant = findVariant(variantId);
    Product product = variant.getProduct();
    List<ProductVariant> variants = product.getVariants();

    if (variants.size() <= 1) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "마지막 남은 옵션은 삭제할 수 없습니다. 상품 전체 삭제(DELETE /products/{id})를 이용하세요.");
    }

    variants.remove(variant);
    productVariantRepository.delete(variant);
    productVariantRepository.flush();
    return ProductResponseDto.from(product);
  }

  private ProductVariant findVariant(Long variantId) {
    return productVariantRepository
        .findById(variantId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품 옵션을 찾을 수 없습니다."));
  }

  private String normalizeRequired(String value, String message) {
    if (!hasText(value)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    return value.trim();
  }

  private String normalizeRequiredUpper(String value, String message) {
    return normalizeRequired(value, message).toUpperCase();
  }

  @Transactional
  public void increaseSalesCount(Long productId, long quantity) {
    if (quantity <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "판매 수량은 1개 이상이어야 합니다.");
    }
    int updated = productRepository.incrementSalesCount(productId, quantity);
    if (updated == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
    }
  }

  @Transactional
  public void decreaseSalesCount(Long productId, long quantity) {
    if (quantity <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "차감 수량은 1개 이상이어야 합니다.");
    }
    int updated = productRepository.decrementSalesCount(productId, quantity);
    if (updated == 0) {
      if (!productRepository.existsById(productId)) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
      }
      throw new ResponseStatusException(HttpStatus.CONFLICT, "누적 판매 수보다 많이 차감할 수 없습니다.");
    }
  }

  @Transactional(readOnly = true)
  public ProductFilterOptionsResponseDto getFilterOptions() {
    return new ProductFilterOptionsResponseDto(
        productRepository.findDistinctGenders(),
        productRepository.findDistinctCategories(),
        productRepository.findDistinctSubCategories(),
        productRepository.findDistinctFits(),
        productRepository.findDistinctPatterns(),
        productRepository.findDistinctLengths(),
        productRepository.findDistinctSleeveLengths(),
        productRepository.findDistinctNecklines(),
        productRepository.findDistinctColors(),
        productRepository.findDistinctSizes(),
        productRepository.findMinPrice(),
        productRepository.findMaxPrice());
  }
}
