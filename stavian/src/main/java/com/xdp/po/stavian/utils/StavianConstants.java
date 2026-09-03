package com.xdp.po.stavian.utils;

/**
 * Hằng số riêng module stavian. KHÔNG import com.xdp.po.utils.ApplicationConstants
 * (module service) — xem README.md trong module này để biết lý do.
 */
public final class StavianConstants {

    private StavianConstants() {
    }

    public static final Integer ENTITY_ACTIVE = 1;
    public static final Integer ENTITY_INACTIVE = 0;

    public static final class ValidationCode {
        private ValidationCode() {
        }

        public static final String sta_po_header_ext_not_found = "sta_po_header_ext_not_found";
        public static final String sta_po_header_ext_already_exists = "sta_po_header_ext_already_exists";

        public static final String sta_po_transaction_ext_not_found = "sta_po_transaction_ext_not_found";
        public static final String sta_po_transaction_ext_already_exists = "sta_po_transaction_ext_already_exists";
    }
}
