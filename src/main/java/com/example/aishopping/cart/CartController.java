package com.example.aishopping.cart;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

  private final CartService cartService;

  @GetMapping
  public CartResponse getCart(Authentication authentication) {
    return cartService.getCart(requireEmail(authentication));
  }

  @PostMapping("/items")
  public CartResponse addItem(
      Authentication authentication, @Valid @RequestBody AddCartItemRequest request) {
    return cartService.addItem(
        requireEmail(authentication), request.variantId(), request.quantity());
  }

  @PatchMapping("/items/{cartItemId}")
  public CartResponse updateItemQuantity(
      Authentication authentication,
      @PathVariable Long cartItemId,
      @Valid @RequestBody UpdateCartItemRequest request) {
    return cartService.updateItemQuantity(
        requireEmail(authentication), cartItemId, request.quantity());
  }

  @DeleteMapping("/items/{cartItemId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteItem(Authentication authentication, @PathVariable Long cartItemId) {
    cartService.deleteItem(requireEmail(authentication), cartItemId);
  }

  @DeleteMapping("/items")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteItems(
      Authentication authentication, @RequestParam(name = "ids", required = false) List<Long> ids) {
    cartService.deleteItems(requireEmail(authentication), ids);
  }

  private String requireEmail(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
    }
    return authentication.getName();
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<ErrorResponse> handleStatus(ResponseStatusException e) {
    String message = e.getReason() != null ? e.getReason() : "요청을 처리할 수 없습니다.";
    return ResponseEntity.status(e.getStatusCode()).body(new ErrorResponse(message));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
    String message =
        e.getBindingResult().getFieldErrors().stream()
            .map(FieldError::getDefaultMessage)
            .findFirst()
            .orElse("입력값을 확인해주세요.");
    return ResponseEntity.badRequest().body(new ErrorResponse(message));
  }

  record AddCartItemRequest(
      @NotNull(message = "상품 옵션을 선택해주세요.") @Positive(message = "올바른 상품 옵션 ID가 아닙니다.")
          Long variantId,
      @NotNull(message = "수량을 입력해주세요.") @Min(value = 1, message = "수량은 1개 이상이어야 합니다.")
          Integer quantity) {}

  record UpdateCartItemRequest(
      @NotNull(message = "수량을 입력해주세요.") @Min(value = 1, message = "수량은 1개 이상이어야 합니다.")
          Integer quantity) {}

  record ErrorResponse(String message) {}
}
