package com.example.aishopping.member;

import java.time.LocalDate;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
public class MemberService {

  private final MemberRepository memberRepository;
  private final PasswordEncoder passwordEncoder;

  @Transactional
  public Member createMember(
      String name,
      String email,
      String password,
      LocalDate birthDate,
      Integer height,
      Member.Gender gender,
      String phone) {
    String normalizedEmail = normalizeEmail(email);
    if (memberRepository.existsByEmail(normalizedEmail)) {
      throw new IllegalStateException("이미 등록된 이메일입니다.");
    }

    Member member = new Member();
    member.setName(name.trim());
    member.setEmail(normalizedEmail);
    member.setPassword(passwordEncoder.encode(password));
    member.setBirthDate(birthDate);
    member.setHeight(height);
    member.setGender(gender);
    member.setPhone(phone.trim());

    return memberRepository.save(member);
  }

  @Transactional(readOnly = true)
  public Member getMember(String email) {
    String normalizedEmail = normalizeEmail(email);
    return memberRepository
        .findByEmail(normalizedEmail)
        .orElseThrow(() -> new IllegalArgumentException("회원 정보를 찾을 수 없습니다."));
  }

  @Transactional
  public Member updateMember(
      String currentEmail,
      String name,
      String email,
      LocalDate birthDate,
      Integer height,
      Member.Gender gender,
      String phone,
      String currentPassword,
      String newPassword) {
    String normalizedNewEmail = normalizeEmail(email);
    Member member = getMember(currentEmail);
    verifyPassword(member, currentPassword);

    if (!member.getEmail().equalsIgnoreCase(normalizedNewEmail)
        && memberRepository.existsByEmailAndIdNot(normalizedNewEmail, member.getId())) {
      throw new IllegalStateException("이미 등록된 이메일입니다.");
    }

    member.setName(name.trim());
    member.setEmail(normalizedNewEmail);
    member.setBirthDate(birthDate);
    member.setHeight(height);
    member.setGender(gender);
    member.setPhone(phone.trim());
    if (newPassword != null && !newPassword.isBlank()) {
      member.setPassword(passwordEncoder.encode(newPassword));
    }

    return memberRepository.saveAndFlush(member);
  }

  @Transactional
  public void deleteMember(String currentEmail, String currentPassword) {
    Member member = getMember(currentEmail);
    verifyPassword(member, currentPassword);
    memberRepository.delete(member);
  }

  private void verifyPassword(Member member, String password) {
    if (!passwordEncoder.matches(password, member.getPassword())) {
      throw new IllegalArgumentException("현재 비밀번호가 일치하지 않습니다.");
    }
  }

  private String normalizeEmail(String email) {
    if (email == null || email.isBlank()) {
      throw new IllegalArgumentException("이메일을 입력해 주세요.");
    }
    return email.trim().toLowerCase(Locale.ROOT);
  }
}
