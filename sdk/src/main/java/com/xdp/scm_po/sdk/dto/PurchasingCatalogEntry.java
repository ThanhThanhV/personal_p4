package com.xdp.scm_po.sdk.dto;

/**
 * Projection SDK phục vụ API PO cũ; MD V2 là nơi sở hữu danh mục, sẽ bỏ cùng danh mục legacy PO.
 */
public interface PurchasingCatalogEntry {

    int ACTIVE = 1;

    String READ_ONLY = "READ_ONLY";

    Long getId();

    default Long getParentId() {
        return null;
    }

    String getCode();

    String getName();

    String getType();

    String getDescription();

    Integer getStatus();
}