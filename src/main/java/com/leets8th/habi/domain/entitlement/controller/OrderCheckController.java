package com.leets8th.habi.domain.entitlement.controller;

import com.leets8th.habi.domain.entitlement.dto.request.OrderCheckRequest;
import com.leets8th.habi.domain.entitlement.dto.response.OrderCheckResponse;
import com.leets8th.habi.domain.entitlement.service.PurchaseStateService;
import com.leets8th.habi.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "주문")
@RestController
@RequiredArgsConstructor
public class OrderCheckController {

    private final PurchaseStateService purchaseStateService;

    @Operation(summary = "권리 확인", description = "결제로 넘어가기 전에 이미 샀는지, 이용권이 있는지 확인. 저장하는 것은 없음")
    @PostMapping("/api/orders/check")
    public OrderCheckResponse check(@LoginMember Long memberId, @Valid @RequestBody OrderCheckRequest request) {
        return purchaseStateService.check(memberId, request);
    }
}
