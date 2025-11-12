package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Date;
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
    Long siteId = -1L;

    @Builder.Default
    String code = "#";

    @Builder.Default
    String name = "#";

    @Builder.Default
    String type = "#";

    @Builder.Default
    Set<String> types = Set.of("#");

    @Builder.Default
    Set<String> transCodes = Set.of("#");

    @Builder.Default
    Set<Integer> statuses = Set.of(-1);

    @Builder.Default
    Set<String> prHeaderCodes = Set.of("#");

    @Builder.Default
    Set<String> poHeaderCodes = Set.of("#");

    @Builder.Default
    Set<String> grHeaderCodes = Set.of("#");

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date fromDate;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date toDate;

    @Builder.Default
    boolean remainingStock = false;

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

    public void setSiteId(Long siteId) {
        this.siteId = siteId == null ? -1L : siteId;
    }

    public void setType(String type) {
        this.type = type == null ? "#" : type;
    }

    public void setTypes(Set<String> types) {
        this.types = ObjectUtils.isEmpty(types) ? Set.of("#") : types;
    }

    public void setTransCodes(Set<String> transCodes) {
        this.transCodes = ObjectUtils.isEmpty(transCodes) ? Set.of("#") : transCodes;
    }

    public void setStatuses(Set<Integer> statuses) {
        this.statuses = ObjectUtils.isEmpty(statuses) ? Set.of(-1) : statuses;
    }

    public void setPrHeaderCodes(Set<String> prHeaderCodes) {
        this.prHeaderCodes = ObjectUtils.isEmpty(prHeaderCodes) ? Set.of("#") : prHeaderCodes;
    }

    public void setPoHeaderCodes(Set<String> poHeaderCodes) {
        this.poHeaderCodes = ObjectUtils.isEmpty(poHeaderCodes) ? Set.of("#") : poHeaderCodes;
    }

    public void setGrHeaderCodes(Set<String> grHeaderCodes) {
        this.grHeaderCodes = ObjectUtils.isEmpty(grHeaderCodes) ? Set.of("#") : grHeaderCodes;
    }

}
