package com.leets8th.habi.domain.product.controller;

import com.leets8th.habi.domain.product.dto.response.ProductDetailStateResponse;
import com.leets8th.habi.domain.product.dto.response.ProductResponse;
import com.leets8th.habi.domain.product.enums.ProductCode;
import com.leets8th.habi.domain.product.service.ProductService;
import com.leets8th.habi.global.security.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "상품")
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @Operation(summary = "상품 목록", description = "순서 고정. 회원이면 구매 상태가 함께 나감")
    @GetMapping
    public List<ProductResponse> findAll(@LoginMember Long memberId) {
        return productService.findAll(memberId);
    }

    @Operation(summary = "상품별 나의 상태", description = "상품 소개 화면의 버튼을 고르는 값. 비회원이면 NONE")
    @GetMapping("/{productCode}/state")
    public ProductDetailStateResponse findState(
            @PathVariable ProductCode productCode, @LoginMember Long memberId) {
        return productService.findState(productCode, memberId);
    }
}
