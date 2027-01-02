package com.leets8th.habi.domain.setting.enums;

import com.leets8th.habi.domain.product.enums.ProductCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 배포 없이 켜고 끄는 스위치 (OPS-01). DB에 값이 없으면 꺼진 것으로 봄
@Getter
@RequiredArgsConstructor
public enum SettingKey {

    SALES_M01("sales.M01"),
    SALES_M02("sales.M02"),
    SALES_M03("sales.M03"),
    SALES_M04("sales.M04"),
    VOUCHER("voucher"),
    EVENT("event"),
    PATH_F04("path.F04"),
    MAINTENANCE("maintenance");

    private final String key;

    public static SettingKey salesOf(ProductCode productCode) {
        return valueOf("SALES_" + productCode.name());
    }
}
