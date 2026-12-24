package com.example.aishopping.member;

import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
public class MemberSecurityService implements UserDetailsService {

  private final MemberRepository memberRepository;

  @Override
  public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
    if (email == null || email.isBlank()) {
      throw new UsernameNotFoundException("이메일을 입력해 주세요.");
    }

    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    Member member =
        memberRepository
            .findByEmail(normalizedEmail)
            .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다."));
    List<GrantedAuthority> authorities =
        List.of(new SimpleGrantedAuthority(member.getRole().getValue()));

    return new User(member.getEmail(), member.getPassword(), authorities);
  }
}
