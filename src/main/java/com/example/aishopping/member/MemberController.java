package com.example.aishopping.member;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("/member")
public class MemberController {

  private final MemberService memberService;

  record MemberInfo(
      Long id,
      String name,
      String email,
      MemberRole role,
      LocalDate birthDate,
      Integer height,
      Member.Gender gender,
      String phone) {
    static MemberInfo from(Member member) {
      return new MemberInfo(
          member.getId(),
          member.getName(),
          member.getEmail(),
          member.getRole(),
          member.getBirthDate(),
          member.getHeight(),
          member.getGender(),
          member.getPhone());
    }
  }

  record LoginStatusResponse(boolean loggedIn, String email) {}

  record ErrorResponse(String message) {}

  record SignupRequest(
      @NotBlank(message = "이름을 입력해주세요.")
          @Size(min = 2, max = 20, message = "이름은 2자 이상 20자 이하로 입력해주세요.")
          String name,
      @NotBlank(message = "이메일을 입력해주세요.") @Email(message = "올바른 이메일 형식이 아닙니다.") String email,
      @NotBlank(message = "비밀번호를 입력해주세요.") @Size(min = 8, max = 20, message = "비밀번호는 8~20자여야 합니다.")
          String password,
      @NotBlank(message = "비밀번호 확인을 입력해주세요.") String password2,
      @NotNull(message = "생년월일을 입력해주세요.") @PastOrPresent(message = "생년월일은 미래 날짜일 수 없습니다.")
          LocalDate birthDate,
      @NotNull(message = "키를 입력해주세요.")
          @Min(value = 50, message = "키는 50cm 이상이어야 합니다.")
          @Max(value = 250, message = "키는 250cm 이하이어야 합니다.")
          Integer height,
      @NotNull(message = "성별을 선택해주세요.") Member.Gender gender,
      @NotBlank(message = "휴대전화 번호를 입력해주세요.")
          @Pattern(
              regexp = "^01[016789]-[0-9]{3,4}-[0-9]{4}$",
              message = "휴대전화 번호는 010-1234-5678 형식으로 입력해주세요.")
          String phone) {
    @AssertTrue(message = "생년월일은 1900-01-01부터 입력할 수 있습니다.")
    public boolean isBirthDateValid() {
      return birthDate == null || !birthDate.isBefore(LocalDate.of(1900, 1, 1));
    }
  }

  record UpdateMemberRequest(
      @NotBlank(message = "이름을 입력해주세요.")
          @Size(min = 2, max = 20, message = "이름은 2자 이상 20자 이하로 입력해주세요.")
          String name,
      @NotBlank(message = "이메일을 입력해주세요.") @Email(message = "올바른 이메일 형식이 아닙니다.") String email,
      @NotNull(message = "생년월일을 입력해주세요.") @PastOrPresent(message = "생년월일은 미래 날짜일 수 없습니다.")
          LocalDate birthDate,
      @NotNull(message = "키를 입력해주세요.")
          @Min(value = 50, message = "키는 50cm 이상이어야 합니다.")
          @Max(value = 250, message = "키는 250cm 이하이어야 합니다.")
          Integer height,
      @NotNull(message = "성별을 선택해주세요.") Member.Gender gender,
      @NotBlank(message = "휴대전화 번호를 입력해주세요.")
          @Pattern(
              regexp = "^01[016789]-[0-9]{3,4}-[0-9]{4}$",
              message = "휴대전화 번호는 010-1234-5678 형식으로 입력해주세요.")
          String phone,
      @NotBlank(message = "현재 비밀번호를 입력해주세요.") String currentPassword,
      @Pattern(regexp = "^$|^.{8,20}$", message = "새 비밀번호는 8~20자여야 합니다.") String newPassword) {
    @AssertTrue(message = "생년월일은 1900-01-01부터 입력할 수 있습니다.")
    public boolean isBirthDateValid() {
      return birthDate == null || !birthDate.isBefore(LocalDate.of(1900, 1, 1));
    }
  }

  record DeleteMemberRequest(@NotBlank(message = "현재 비밀번호를 입력해주세요.") String currentPassword) {}

  @PostMapping("/signup")
  public ResponseEntity<MemberInfo> signup(@Valid @RequestBody SignupRequest request) {
    if (!request.password().equals(request.password2())) {
      throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
    }
    Member saved =
        memberService.createMember(
            request.name(),
            request.email(),
            request.password(),
            request.birthDate(),
            request.height(),
            request.gender(),
            request.phone());
    return ResponseEntity.status(HttpStatus.CREATED).body(MemberInfo.from(saved));
  }

  @GetMapping("/me")
  public MemberInfo me(Authentication authentication) {
    return MemberInfo.from(memberService.getMember(authentication.getName()));
  }

  @PutMapping("/me")
  public MemberInfo update(
      @Valid @RequestBody UpdateMemberRequest request,
      Authentication authentication,
      HttpServletRequest httpRequest,
      HttpServletResponse httpResponse) {
    String currentEmail = authentication.getName();
    Member updated =
        memberService.updateMember(
            currentEmail,
            request.name(),
            request.email(),
            request.birthDate(),
            request.height(),
            request.gender(),
            request.phone(),
            request.currentPassword(),
            request.newPassword());

    if (!currentEmail.equalsIgnoreCase(updated.getEmail())) {
      new SecurityContextLogoutHandler().logout(httpRequest, httpResponse, authentication);
    }
    return MemberInfo.from(updated);
  }

  @DeleteMapping("/me")
  public ResponseEntity<Void> delete(
      @Valid @RequestBody DeleteMemberRequest request,
      Authentication authentication,
      HttpServletRequest httpRequest,
      HttpServletResponse httpResponse) {
    memberService.deleteMember(authentication.getName(), request.currentPassword());
    new SecurityContextLogoutHandler().logout(httpRequest, httpResponse, authentication);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/status")
  public ResponseEntity<LoginStatusResponse> loginStatus(Authentication authentication) {
    boolean loggedIn =
        authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken);
    if (loggedIn) {
      return ResponseEntity.ok(new LoginStatusResponse(true, authentication.getName()));
    }
    return ResponseEntity.ok(new LoginStatusResponse(false, null));
  }

  @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
  public ResponseEntity<ErrorResponse> memberError(RuntimeException exception) {
    return ResponseEntity.badRequest().body(new ErrorResponse(exception.getMessage()));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> validationError(MethodArgumentNotValidException exception) {
    String message =
        exception.getBindingResult().getFieldErrors().stream()
            .map(error ->
                error.getDefaultMessage() != null
                    ? error.getDefaultMessage()
                    : error.getField() + " 값이 올바르지 않습니다.")
            .findFirst()
            .orElse("입력값을 확인해 주세요.");
    return ResponseEntity.badRequest().body(new ErrorResponse(message));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> duplicateError() {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("이미 사용 중인 정보입니다."));
  }
}
