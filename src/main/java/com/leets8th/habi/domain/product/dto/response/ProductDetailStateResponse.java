package com.leets8th.habi.domain.product.dto.response;

import com.leets8th.habi.domain.entitlement.dto.response.ProductStateResponse;
import com.leets8th.habi.domain.product.enums.ProductCode;

public record ProductDetailStateResponse(
        ProductCode code, int price, boolean salesOpen, boolean voucherOpen, ProductStateResponse mine) {
}
