package com.example.aishopping.cart;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends JpaRepository<Cart, Long> {

  Optional<Cart> findByMemberId(Long memberId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT c FROM Cart c WHERE c.member.id = :memberId")
  Optional<Cart> findWithLockByMemberId(@Param("memberId") Long memberId);

  @Modifying
  @Query(
      value =
          """
          INSERT INTO cart (member_id, created_at, updated_at)
          VALUES (:memberId, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
          ON CONFLICT (member_id) DO NOTHING
          """,
      nativeQuery = true)
  void insertIfNotExists(@Param("memberId") Long memberId);
}
