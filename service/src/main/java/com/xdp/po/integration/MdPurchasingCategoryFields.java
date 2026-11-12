package com.xdp.po.integration;

import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.scm_po.sdk.dto.DeliveryTermsDTO;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;

public final class MdPurchasingCategoryFields {

    private MdPurchasingCategoryFields() {
    }

    public static String text(CategoryDetailsDTO category, String key) {
        Object value = category.getProps() == null ? null : category.getProps().get(key);
        return value instanceof String text ? text : null;
    }

    public static Long duration(CategoryDetailsDTO category) {
        Object value = category.getProps() == null ? null : category.getProps().get("duration");
        return value instanceof Number number ? number.longValue() : null;
    }

    public static PurTypeDTO purchaseType(CategoryDetailsDTO category) {
        return PurTypeDTO.builder()
                .id(category.getId()).code(category.getCode()).name(category.getName())
                .type(text(category, "type")).duration(duration(category))
                .transType(text(category, "transType")).itemType(text(category, "itemType"))
                .description(category.getDescription()).status(category.getStatus()).build();
    }

    public static DeliveryTermsDTO deliveryTerm(CategoryDetailsDTO category) {
        return DeliveryTermsDTO.builder()
                .id(category.getId()).code(category.getCode()).name(category.getName())
                .type(text(category, "deliveryTermType")).locale(category.getLocale())
                .description(category.getDescription()).status(category.getStatus()).build();
    }
}
