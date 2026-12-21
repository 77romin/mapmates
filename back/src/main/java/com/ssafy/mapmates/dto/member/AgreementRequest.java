package com.ssafy.mapmates.dto.member;

import jakarta.validation.constraints.NotNull;

public record AgreementRequest(
        @NotNull(message = "약관 코드가 필요해요") AgreementCode code,
        boolean agreed) {
}
