package com.example.aishopping.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class MemberSecurityServiceTest {

  @Mock private MemberRepository memberRepository;

  @InjectMocks private MemberSecurityService memberSecurityService;

  @Test
  @DisplayName("이름이 admin이어도 DB role이 USER면 이메일을 username으로 하고 ROLE_USER만 부여한다")
  void loadUserByUsernameNormalizesEmailAndUsesDbRole() {
    Member member = new Member();
    member.setName("admin");
    member.setEmail("testuser@ondo.com");
    member.setPassword("encoded-pw");
    member.setRole(MemberRole.USER);

    when(memberRepository.findByEmail("testuser@ondo.com")).thenReturn(Optional.of(member));

    UserDetails details = memberSecurityService.loadUserByUsername("  TestUser@Ondo.com  ");

    assertThat(details.getUsername()).isEqualTo("testuser@ondo.com");
    assertThat(details.getPassword()).isEqualTo("encoded-pw");
    assertThat(details.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_USER");
  }

  @Test
  @DisplayName("DB role이 ADMIN이면 ROLE_ADMIN 권한을 부여한다")
  void loadUserByUsernameReturnsAdminAuthority() {
    Member member = new Member();
    member.setName("운영자");
    member.setEmail("owner@ondo.com");
    member.setPassword("encoded-pw");
    member.setRole(MemberRole.ADMIN);

    when(memberRepository.findByEmail("owner@ondo.com")).thenReturn(Optional.of(member));

    UserDetails details = memberSecurityService.loadUserByUsername("owner@ondo.com");

    assertThat(details.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_ADMIN");
  }

  @Test
  @DisplayName("null 또는 공백 이메일은 DB 조회 없이 UsernameNotFoundException이 발생한다")
  void loadUserByUsernameThrowsWhenBlank() {
    assertThatThrownBy(() -> memberSecurityService.loadUserByUsername(null))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessage("이메일을 입력해 주세요.");

    assertThatThrownBy(() -> memberSecurityService.loadUserByUsername("   "))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessage("이메일을 입력해 주세요.");

    verifyNoInteractions(memberRepository);
  }

  @Test
  @DisplayName("존재하지 않는 이메일이면 UsernameNotFoundException이 발생한다")
  void loadUserByUsernameThrowsWhenNotFound() {
    when(memberRepository.findByEmail("missing@ondo.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> memberSecurityService.loadUserByUsername("missing@ondo.com"))
        .isInstanceOf(UsernameNotFoundException.class)
        .hasMessage("사용자를 찾을 수 없습니다.");
  }
}
