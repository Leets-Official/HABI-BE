package com.leets8th.habi.domain.product.dto.response;

import com.leets8th.habi.domain.entitlement.enums.DisplayState;
import com.leets8th.habi.domain.product.enums.ProductCode;

// state는 비회원이거나 구매 정보를 불러오지 못하면 null. 이때 프론트는 배지를 숨김
public record ProductResponse(
        ProductCode code,
        String title,
        String question,
        String target,
        int price,
        int chapterCount,
        boolean salesOpen,
        DisplayState state
) {

    public static ProductResponse of(ProductCode code, boolean salesOpen, DisplayState state) {
        return new ProductResponse(code, code.getTitle(), code.getQuestion(), code.getTarget(),
                code.getPrice(), code.getChapterCount(), salesOpen, state);
    }
}
