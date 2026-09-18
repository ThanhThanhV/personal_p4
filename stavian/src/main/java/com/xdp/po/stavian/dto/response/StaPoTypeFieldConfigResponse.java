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

    private List<String> header;
    private List<String> item;
}
