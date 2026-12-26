package com.example.aishopping.cart;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

  @Query(
      """
      SELECT ci FROM CartItem ci
      JOIN FETCH ci.variant v
      JOIN FETCH v.product p
      WHERE ci.cart.id = :cartId
      ORDER BY ci.id ASC
      """)
  List<CartItem> findAllWithVariantAndProductByCartId(@Param("cartId") Long cartId);

  Optional<CartItem> findByCartIdAndVariantId(Long cartId, Long variantId);

  @Query(
      """
      SELECT ci FROM CartItem ci
      JOIN FETCH ci.cart c
      JOIN FETCH c.member m
      JOIN FETCH ci.variant v
      JOIN FETCH v.product p
      WHERE ci.id = :cartItemId AND m.email = :email
      """)
  Optional<CartItem> findByIdAndMemberEmailWithDetails(
      @Param("cartItemId") Long cartItemId, @Param("email") String email);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("DELETE FROM CartItem ci WHERE ci.cart.id = :cartId")
  void deleteAllByCartId(@Param("cartId") Long cartId);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("DELETE FROM CartItem ci WHERE ci.cart.id = :cartId AND ci.id IN :ids")
  int deleteAllByCartIdAndIdIn(@Param("cartId") Long cartId, @Param("ids") Collection<Long> ids);
}
