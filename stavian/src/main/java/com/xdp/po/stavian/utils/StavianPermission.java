package com.xdp.po.stavian.utils;

/**
 * Permission action code cho @ActionMapping trong controller module stavian.
 * KHÔNG import com.xdp.po.utils.ApplicationPermission (module service).
 */
public final class StavianPermission {

    private StavianPermission() {
    }

    public static final String CREATE = "STA_PO_HEADER_EXT_CREATE";
    public static final String UPDATE = "STA_PO_HEADER_EXT_UPDATE";
    public static final String VIEW = "STA_PO_HEADER_EXT_VIEW";
}
