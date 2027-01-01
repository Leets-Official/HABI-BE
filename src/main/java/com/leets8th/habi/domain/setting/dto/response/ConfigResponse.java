package com.leets8th.habi.domain.setting.dto.response;

import com.leets8th.habi.domain.product.enums.ProductCode;
import com.leets8th.habi.domain.setting.enums.SettingKey;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record ConfigResponse(
        Map<ProductCode, Boolean> salesOpen,
        boolean voucherOpen,
        boolean eventOpen,
        boolean f04Open,
        boolean maintenance
) {

    public static ConfigResponse from(Set<SettingKey> enabled) {
        return new ConfigResponse(
                Arrays.stream(ProductCode.values()).collect(Collectors.toMap(
                        code -> code, code -> enabled.contains(SettingKey.salesOf(code)), (a, b) -> a, TreeMap::new)),
                enabled.contains(SettingKey.VOUCHER),
                enabled.contains(SettingKey.EVENT),
                enabled.contains(SettingKey.PATH_F04),
                enabled.contains(SettingKey.MAINTENANCE));
    }
}
