package com.leets8th.habi.domain.product.service;

import com.leets8th.habi.domain.entitlement.dto.response.ProductStateResponse;
import com.leets8th.habi.domain.entitlement.service.PurchaseStateService;
import com.leets8th.habi.domain.product.dto.response.ProductDetailStateResponse;
import com.leets8th.habi.domain.product.dto.response.ProductResponse;
import com.leets8th.habi.domain.product.enums.ProductCode;
import com.leets8th.habi.domain.setting.enums.SettingKey;
import com.leets8th.habi.domain.setting.service.AppSettingService;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final AppSettingService appSettingService;
    private final PurchaseStateService purchaseStateService;

    public List<ProductResponse> findAll(Long memberId) {
        Set<SettingKey> enabled = appSettingService.findEnabled();
        Map<ProductCode, ProductStateResponse> states = findStatesOrEmpty(memberId);
        return Arrays.stream(ProductCode.values())
                .map(code -> ProductResponse.of(code, enabled.contains(SettingKey.salesOf(code)),
                        states.containsKey(code) ? states.get(code).state() : null))
                .toList();
    }

    // 목록과 달리 구매 정보를 불러오지 못하면 오류로 응답. 이미 산 사람에게 결제 버튼이 보이면 안 됨 (PRD-05)
    public ProductDetailStateResponse findState(ProductCode productCode, Long memberId) {
        Set<SettingKey> enabled = appSettingService.findEnabled();
        ProductStateResponse mine = memberId == null
                ? ProductStateResponse.none()
                : purchaseStateService.findStates(memberId).get(productCode);
        return new ProductDetailStateResponse(productCode, productCode.getPrice(),
                enabled.contains(SettingKey.salesOf(productCode)),
                productCode.isVoucherUsable() && enabled.contains(SettingKey.VOUCHER), mine);
    }

    // 구매 정보를 불러오지 못해도 상품 목록은 보여줌 (PRD-01)
    private Map<ProductCode, ProductStateResponse> findStatesOrEmpty(Long memberId) {
        if (memberId == null) {
            return Map.of();
        }
        try {
            return purchaseStateService.findStates(memberId);
        } catch (RuntimeException e) {
            log.error("Failed to load purchase states", e);
            return Map.of();
        }
    }
}
