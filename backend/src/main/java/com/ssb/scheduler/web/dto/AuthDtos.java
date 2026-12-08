package com.ssb.scheduler.web.dto;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record SignupRequest(
            @NotBlank(message = "비밀번호를 입력해 주세요.")
            @Size(min = 8, max = 72, message = "비밀번호는 8~72자입니다.")
            String password,
            @NotBlank(message = "이름을 입력해 주세요.")
            @Size(max = 20, message = "이름은 20자 이하입니다.")
            String name,
            /** 뒤 2자리(예: 98). 서버에서 4자리로 변환 */
            @NotNull(message = "출생연도 뒤 2자리를 입력해 주세요.")
            Integer birthYear,
            @NotBlank(message = "성별을 선택해 주세요.")
            @Pattern(regexp = "^[MF]$", message = "성별을 선택해 주세요.")
            String gender,
            @NotBlank(message = "이메일을 입력해 주세요.")
            @Email(message = "이메일 형식이 올바르지 않습니다.")
            @Size(max = 100, message = "이메일은 100자 이하입니다.")
            String email,
            @Size(max = 20) List<@Size(max = 20) String> preferredGames) {
    }

    public record LoginRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Size(max = 100) String email,
            @NotBlank(message = "비밀번호를 입력해 주세요.") @Size(max = 72) String password,
            boolean keepLogin) {
    }

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record TokenResponse(String accessToken, String refreshToken, OffsetDateTime refreshExpiresAt,
                                MemberDtos.MemberResponse member) {
    }

    public record ResetRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Email(message = "이메일 형식이 올바르지 않습니다.") @Size(max = 100) String email) {
    }

    public record ResetConfirmRequest(
            @NotBlank(message = "이메일을 입력해 주세요.") @Size(max = 100) String email,
            @NotBlank(message = "인증코드를 입력해 주세요.") @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "인증코드는 숫자 6자리입니다.") String code,
            @NotBlank @Size(min = 8, max = 72, message = "비밀번호는 8~72자입니다.") String newPassword) {
    }

    /** 이메일 사용 가능 여부 + 안 되는 이유 */
    public record AvailableResponse(boolean available, String reason) {
    }

    public record MessageResponse(String message) {
    }
}
