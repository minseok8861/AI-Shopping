package com.example.aishopping.cart;

import com.example.aishopping.member.Member;
import com.example.aishopping.member.MemberRepository;
import com.example.aishopping.product.ProductVariant;
import com.example.aishopping.product.ProductVariantRepository;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CartService {

  private final CartRepository cartRepository;
  private final CartItemRepository cartItemRepository;
  private final MemberRepository memberRepository;
  private final ProductVariantRepository productVariantRepository;

  public CartResponse getCart(String rawEmail) {
    Member member = findMember(rawEmail);
    return cartRepository
        .findByMemberId(member.getId())
        .map(cart -> buildCartResponse(cart.getId()))
        .orElseGet(CartResponse::empty);
  }

  @Transactional
  public CartResponse addItem(String rawEmail, Long variantId, int quantity) {
    if (quantity <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수량은 1개 이상이어야 합니다.");
    }

    Member member = findMember(rawEmail);
    ProductVariant variant =
        productVariantRepository
            .findById(variantId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "상품 옵션을 찾을 수 없습니다."));

    cartRepository.insertIfNotExists(member.getId());
    Cart cart =
        cartRepository
            .findWithLockByMemberId(member.getId())
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "장바구니를 준비할 수 없습니다."));

    CartItem existing =
        cartItemRepository.findByCartIdAndVariantId(cart.getId(), variantId).orElse(null);

    if (existing == null) {
      validateStock(variant, quantity);
      cartItemRepository.saveAndFlush(CartItem.create(cart, variant, quantity));
    } else {
      int newQuantity = safeAdd(existing.getQuantity(), quantity, variant);
      validateStock(variant, newQuantity);
      existing.changeQuantity(newQuantity);
    }

    return buildCartResponse(cart.getId());
  }

  @Transactional
  public CartResponse updateItemQuantity(String rawEmail, Long cartItemId, int quantity) {
    if (quantity <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수량은 1개 이상이어야 합니다.");
    }

    String email = normalizeEmail(rawEmail);
    CartItem item =
        cartItemRepository
            .findByIdAndMemberEmailWithDetails(cartItemId, email)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "장바구니 항목을 찾을 수 없습니다."));

    validateStock(item.getVariant(), quantity);
    item.changeQuantity(quantity);

    return buildCartResponse(item.getCart().getId());
  }

  @Transactional
  public void deleteItem(String rawEmail, Long cartItemId) {
    String email = normalizeEmail(rawEmail);
    CartItem item =
        cartItemRepository
            .findByIdAndMemberEmailWithDetails(cartItemId, email)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "장바구니 항목을 찾을 수 없습니다."));

    cartItemRepository.delete(item);
  }

  @Transactional
  public void deleteItems(String rawEmail, List<Long> ids) {
    Member member = findMember(rawEmail);
    Cart cart = cartRepository.findByMemberId(member.getId()).orElse(null);
    if (cart == null) {
      return;
    }

    if (ids == null) {
      cartItemRepository.deleteAllByCartId(cart.getId());
      return;
    }

    List<Long> targetIds = ids.stream().filter(Objects::nonNull).distinct().toList();
    if (!targetIds.isEmpty()) {
      cartItemRepository.deleteAllByCartIdAndIdIn(cart.getId(), targetIds);
    }
  }

  private CartResponse buildCartResponse(Long cartId) {
    return CartResponse.from(cartItemRepository.findAllWithVariantAndProductByCartId(cartId));
  }

  private Member findMember(String rawEmail) {
    String email = normalizeEmail(rawEmail);
    return memberRepository
        .findByEmail(email)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "회원 정보를 찾을 수 없습니다."));
  }

  private String normalizeEmail(String rawEmail) {
    if (rawEmail == null || rawEmail.isBlank()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
    }
    return rawEmail.trim().toLowerCase(Locale.ROOT);
  }

  private int availableStock(ProductVariant variant) {
    return variant.getStockQuantity() == null ? 0 : Math.max(variant.getStockQuantity(), 0);
  }

  private int safeAdd(int current, int delta, ProductVariant variant) {
    try {
      return Math.addExact(current, delta);
    } catch (ArithmeticException e) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "재고가 부족합니다. (현재 재고: " + availableStock(variant) + "개)");
    }
  }

  private void validateStock(ProductVariant variant, int requestedQuantity) {
    int stock = availableStock(variant);
    if (stock == 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "품절된 상품 옵션입니다.");
    }
    if (requestedQuantity > stock) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "재고가 부족합니다. (현재 재고: " + stock + "개)");
    }
  }
}
