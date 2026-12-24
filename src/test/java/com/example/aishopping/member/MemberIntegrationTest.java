package com.example.aishopping.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.aishopping.member.Member.Gender;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

  @Mock private MemberRepository memberRepository;

  @Mock private PasswordEncoder passwordEncoder;

  @InjectMocks private MemberService memberService;

  @Test
  @DisplayName("회원가입 시 이메일 정규화, 이름·연락처 공백 제거, 비밀번호 암호화, 기본 USER 권한이 적용된다")
  void createMemberNormalizesEmailTrimsFieldsAndEncodesPassword() {
    when(memberRepository.existsByEmail("testuser@ondo.com")).thenReturn(false);
    when(passwordEncoder.encode("password1234")).thenReturn("encoded-pw");
    when(memberRepository.save(any(Member.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    Member saved =
        memberService.createMember(
            "  홍길동  ",
            "  TestUser@Ondo.com  ",
            "password1234",
            LocalDate.of(1999, 5, 10),
            175,
            Gender.MEN,
            "  010-1234-5678  ");

    assertThat(saved.getName()).isEqualTo("홍길동");
    assertThat(saved.getEmail()).isEqualTo("testuser@ondo.com");
    assertThat(saved.getPassword()).isEqualTo("encoded-pw");
    assertThat(saved.getBirthDate()).isEqualTo(LocalDate.of(1999, 5, 10));
    assertThat(saved.getHeight()).isEqualTo(175);
    assertThat(saved.getGender()).isEqualTo(Gender.MEN);
    assertThat(saved.getPhone()).isEqualTo("010-1234-5678");
    assertThat(saved.getRole()).isEqualTo(MemberRole.USER);
    verify(memberRepository).save(any(Member.class));
  }

  @Test
  @DisplayName("정규화된 이메일이 이미 존재하면 회원가입 시 IllegalStateException이 발생한다")
  void createMemberThrowsWhenNormalizedEmailExists() {
    when(memberRepository.existsByEmail("testuser@ondo.com")).thenReturn(true);

    assertThatThrownBy(() ->
            memberService.createMember(
                "김철수",
                "TESTUSER@ONDO.COM",
                "password1234",
                LocalDate.of(1999, 5, 10),
                175,
                Gender.MEN,
                "010-1234-5678"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이미 등록된 이메일입니다.");

    verify(memberRepository, never()).save(any());
    verify(passwordEncoder, never()).encode(any());
  }

  @Test
  @DisplayName("이메일이 공백이면 저장소를 조회하지 않고 예외가 발생한다")
  void createMemberThrowsWhenEmailIsBlank() {
    assertThatThrownBy(() ->
            memberService.createMember(
                "김철수",
                "   ",
                "password1234",
                LocalDate.of(1999, 5, 10),
                175,
                Gender.MEN,
                "010-1234-5678"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("이메일을 입력해 주세요.");

    verifyNoInteractions(memberRepository, passwordEncoder);
  }

  @Test
  @DisplayName("회원 조회 시 이메일을 소문자·공백 제거 후 조회한다")
  void getMemberNormalizesEmail() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-pw", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));

    Member found = memberService.getMember("  TestUser@Ondo.com  ");

    assertThat(found).isSameAs(member);
  }

  @Test
  @DisplayName("존재하지 않는 이메일 조회 시 IllegalArgumentException이 발생한다")
  void getMemberThrowsWhenNotFound() {
    when(memberRepository.findByEmail("missing@ondo.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> memberService.getMember("missing@ondo.com"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("회원 정보를 찾을 수 없습니다.");
  }

  @Test
  @DisplayName("이메일·비밀번호를 유지한 수정은 중복 체크와 재암호화를 건너뛴다")
  void updateMemberKeepsPasswordAndSkipsDuplicateCheckWhenEmailUnchanged() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("password1234", "encoded-old")).thenReturn(true);
    when(memberRepository.saveAndFlush(member)).thenReturn(member);

    Member updated =
        memberService.updateMember(
            "TestUser@Ondo.com",
            "  홍길동수정  ",
            "TESTUSER@ONDO.COM",
            LocalDate.of(1999, 5, 10),
            178,
            Gender.MEN,
            "  010-9876-5432  ",
            "password1234",
            "   ");

    assertThat(updated.getName()).isEqualTo("홍길동수정");
    assertThat(updated.getEmail()).isEqualTo("testuser@ondo.com");
    assertThat(updated.getHeight()).isEqualTo(178);
    assertThat(updated.getPhone()).isEqualTo("010-9876-5432");
    assertThat(updated.getPassword()).isEqualTo("encoded-old");
    verify(memberRepository, never()).existsByEmailAndIdNot(any(), any());
    verify(passwordEncoder, never()).encode(any());
    verify(memberRepository).saveAndFlush(member);
  }

  @Test
  @DisplayName("이메일과 새 비밀번호를 함께 변경하면 정규화·중복 체크·재암호화 후 flush한다")
  void updateMemberChangesEmailAndPassword() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("password1234", "encoded-old")).thenReturn(true);
    when(memberRepository.existsByEmailAndIdNot("changed@ondo.com", 1L)).thenReturn(false);
    when(passwordEncoder.encode("newpass1234")).thenReturn("encoded-new");
    when(memberRepository.saveAndFlush(member)).thenReturn(member);

    Member updated =
        memberService.updateMember(
            "testuser@ondo.com",
            "홍길동수정",
            "  Changed@Ondo.com  ",
            LocalDate.of(1999, 5, 10),
            178,
            Gender.MEN,
            "010-9876-5432",
            "password1234",
            "newpass1234");

    assertThat(updated.getEmail()).isEqualTo("changed@ondo.com");
    assertThat(updated.getPassword()).isEqualTo("encoded-new");
    verify(memberRepository).saveAndFlush(member);
  }

  @Test
  @DisplayName("다른 회원이 쓰는 이메일로 변경하면 예외가 발생하고 저장하지 않는다")
  void updateMemberThrowsWhenNewEmailUsedByAnotherMember() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("password1234", "encoded-old")).thenReturn(true);
    when(memberRepository.existsByEmailAndIdNot("other@ondo.com", 1L)).thenReturn(true);

    assertThatThrownBy(() ->
            memberService.updateMember(
                "testuser@ondo.com",
                "홍길동",
                "other@ondo.com",
                LocalDate.of(1999, 5, 10),
                178,
                Gender.MEN,
                "010-9876-5432",
                "password1234",
                ""))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("이미 등록된 이메일입니다.");

    verify(memberRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("수정 시 현재 비밀번호가 틀리면 예외가 발생하고 저장하지 않는다")
  void updateMemberThrowsWhenCurrentPasswordMismatch() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("wrongpass", "encoded-old")).thenReturn(false);

    assertThatThrownBy(() ->
            memberService.updateMember(
                "testuser@ondo.com",
                "홍길동",
                "changed@ondo.com",
                LocalDate.of(1999, 5, 10),
                178,
                Gender.MEN,
                "010-9876-5432",
                "wrongpass",
                "newpass1234"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("현재 비밀번호가 일치하지 않습니다.");

    verify(memberRepository, never()).existsByEmailAndIdNot(any(), any());
    verify(memberRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("탈퇴 시 현재 비밀번호가 일치하면 회원을 삭제한다")
  void deleteMemberDeletesWhenPasswordMatches() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("password1234", "encoded-old")).thenReturn(true);

    memberService.deleteMember("testuser@ondo.com", "password1234");

    verify(memberRepository).delete(member);
  }

  @Test
  @DisplayName("탈퇴 시 현재 비밀번호가 틀리면 삭제하지 않고 예외가 발생한다")
  void deleteMemberThrowsWhenPasswordMismatch() {
    Member member =
        createSampleMember(1L, "홍길동", "testuser@ondo.com", "encoded-old", MemberRole.USER);
    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));
    when(passwordEncoder.matches("wrongpass", "encoded-old")).thenReturn(false);

    assertThatThrownBy(() -> memberService.deleteMember("testuser@ondo.com", "wrongpass"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("현재 비밀번호가 일치하지 않습니다.");

    verify(memberRepository, never()).delete(any());
  }

  private Member createSampleMember(
      Long id, String name, String email, String password, MemberRole role) {
    Member member = new Member();
    ReflectionTestUtils.setField(member, "id", id);
    member.setName(name);
    member.setEmail(email);
    member.setPassword(password);
    member.setBirthDate(LocalDate.of(1999, 5, 10));
    member.setHeight(175);
    member.setGender(Gender.MEN);
    member.setPhone("010-1234-5678");
    member.setRole(role);
    return member;
  }
}
