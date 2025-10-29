package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.util.Objects;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BasicSearch {

    // Tìm kiếm theo mã giao dịch, mã hóa đơn , số chứng từ
    @Builder.Default
    String keyword = "#";

    @Builder.Default
    Integer status = -1;

    @Builder.Default
    String code = "#";

    @Builder.Default
    String name = "#";

    @Builder.Default
    String type = "#";

    @Builder.Default
    Set<String> types = Set.of("#");

    @Builder.Default
    Set<String> transTypes = Set.of("#");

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

    public void setTypes(Set<String> types) {
        this.types = ObjectUtils.isEmpty(types) ? Set.of("#") : types;
    }

    public void setTransTypes(Set<String> transTypes) {
        this.transTypes = ObjectUtils.isEmpty(transTypes) ? Set.of("#") : transTypes;
    }

}
