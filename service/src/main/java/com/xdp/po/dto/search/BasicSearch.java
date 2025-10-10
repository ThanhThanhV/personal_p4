package com.xdp.po.dto.search;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.StringUtils;

import java.util.Objects;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class BasicSearch {

    // Tìm kiếm theo mã giao dịch, mã hóa đơn , số chứng từ
    @Builder.Default
    private String keyword = "#";

    @Builder.Default
    private Integer status = -1;

    @Builder.Default
    private String code = "#";

    @Builder.Default
    private String name = "#";

    @Builder.Default
    private String type = "#";

    public String getKeyword() {
        return (keyword == null || keyword.isEmpty()) ? "#" : keyword.toLowerCase();
    }

    public Integer getStatus() {
        return status == null ? -1 : status;
    }

    public String getCode() {
        return (code == null || code.isEmpty()) ? "#" : code;
    }

    public String getName() {
        return (name == null || name.isEmpty()) ? "#" : name;
    }

    public String getType() {
        return (type == null || type.isEmpty()) ? "#" : type;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword == null ? "#" : keyword;
    }

    public void setStatus(Integer status) {
        this.status = status == null ? -1 : status;
    }

}
