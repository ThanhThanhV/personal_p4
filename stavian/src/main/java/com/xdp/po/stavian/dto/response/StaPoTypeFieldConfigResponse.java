package com.xdp.po.stavian.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/** Danh sách field bắt buộc (header/item) cho 1 PO type — FE dùng để hiện dấu bắt buộc trên form. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaPoTypeFieldConfigResponse implements Serializable {

    private List<FieldItem> header;
    private List<FieldItem> item;

    /** 1 field bắt buộc: tên kỹ thuật (khớp key trong extData) + i18n key để FE dịch hiển thị. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldItem implements Serializable {
        private String fieldName;
        /** Key trong bundle dịch của ui-scm-po, vd "scm_po.po_header.field.destination_point". Có thể null. */
        private String labelKey;
    }
}
