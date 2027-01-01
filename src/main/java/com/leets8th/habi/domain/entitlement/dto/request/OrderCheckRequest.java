package com.leets8th.habi.domain.entitlement.dto.request;

import com.leets8th.habi.domain.product.enums.ProductCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.media.Schema;

public record OrderCheckRequest(
        @NotNull ProductCode productCode,
        @Schema(description = "M03·M04의 상대방 생일. M01·M02는 비워 둠") @Valid BirthInput partner
) {

    @Schema(hidden = true)
    @AssertTrue
    public boolean isPartnerPresentWhenNeeded() {
        return productCode == null || productCode.isOncePerMember() || partner != null;
    }

    public record BirthInput(
            @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String birthDate,
            @NotBlank @Pattern(regexp = "SOLAR|LUNAR") String calendarType,
            Boolean leapMonth
    ) {

        // 생일이 로그에 남지 않게 함
        @Override
        public String toString() {
            return "BirthInput[hidden]";
        }
    }
}
