package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BasicSearch {

    // ===== Default constants =====
    static final String DEFAULT_STRING = "#";
    static final Long DEFAULT_LONG = -1L;
    static final Integer DEFAULT_INT = -1;
    static final Set<String> DEFAULT_STRING_SET = Set.of(DEFAULT_STRING);
    static final Set<Long> DEFAULT_LONG_SET = Set.of(DEFAULT_LONG);
    static final Set<Integer> DEFAULT_INT_SET = Set.of(DEFAULT_INT);

    Set<Long> ids;

    // Tìm kiếm theo mã giao dịch, mã hóa đơn , số chứng từ
    @Builder.Default
    String keyword = DEFAULT_STRING;

    @Builder.Default
    Integer status = DEFAULT_INT;

    @Builder.Default
    String siteCode = DEFAULT_STRING;

    @Builder.Default
    Set<String> siteCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> warehouseCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> itemCodes = DEFAULT_STRING_SET;

    @Builder.Default
    String code = DEFAULT_STRING;

    @Builder.Default
    String name = DEFAULT_STRING;

    @Builder.Default
    String type = DEFAULT_STRING;

    @Builder.Default
    Set<String> types = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> transCodes = DEFAULT_STRING_SET;

    // 0: Viec toi yeu cau, 1: Viec toi phai lam, 2: Viec toi da hoan thanh
    @Builder.Default
    Integer statusWork = DEFAULT_INT;

    @Builder.Default
    Set<Integer> statuses = DEFAULT_INT_SET;

    @Builder.Default
    Set<String> creators = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> prHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> poHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> grHeaderCodes = DEFAULT_STRING_SET;

    Instant fromDate;

    Instant toDate;

    @Builder.Default
    boolean remainingStock = false;

    public String getKeyword() {
        return (keyword == null || keyword.isEmpty()) ? DEFAULT_STRING : keyword.toLowerCase();
    }

    public Integer getStatus() {
        return status == null ? DEFAULT_INT : status;
    }

    public String getCode() {
        return (code == null || code.isEmpty()) ? DEFAULT_STRING : code;
    }

    public String getName() {
        return (name == null || name.isEmpty()) ? DEFAULT_STRING : name;
    }

    public String getType() {
        return (type == null || type.isEmpty()) ? DEFAULT_STRING : type;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword == null ? DEFAULT_STRING : keyword;
    }

    public void setStatus(Integer status) {
        this.status = status == null ? DEFAULT_INT : status;
    }

    public void setSiteCode(String siteCode) {
        this.siteCode = siteCode == null ? DEFAULT_STRING : siteCode;
    }

    public void setSiteCodes(Set<String> siteCodes) {
        this.siteCodes = ObjectUtils.isEmpty(siteCodes) ? DEFAULT_STRING_SET : siteCodes;
    }

    public void setWarehouseCodes(Set<String> warehouseCodes) {
        this.warehouseCodes = ObjectUtils.isEmpty(warehouseCodes) ? DEFAULT_STRING_SET : warehouseCodes;
    }

    public void setItemCodes(Set<String> itemCodes) {
        this.itemCodes = ObjectUtils.isEmpty(itemCodes) ? DEFAULT_STRING_SET : itemCodes;
    }

    public void setType(String type) {
        this.type = type == null ? DEFAULT_STRING : type;
    }

    public void setTypes(Set<String> types) {
        this.types = ObjectUtils.isEmpty(types) ? DEFAULT_STRING_SET : types;
    }

    public void setTransCodes(Set<String> transCodes) {
        this.transCodes = ObjectUtils.isEmpty(transCodes) ? DEFAULT_STRING_SET : transCodes;
    }

    public void setStatuses(Set<Integer> statuses) {
        this.statuses = ObjectUtils.isEmpty(statuses) ? DEFAULT_INT_SET : statuses;
    }

    public void setCreators(Set<String> creators) {
        this.creators = ObjectUtils.isEmpty(creators) ? DEFAULT_STRING_SET : creators;
    }

    public void setPrHeaderCodes(Set<String> prHeaderCodes) {
        this.prHeaderCodes = ObjectUtils.isEmpty(prHeaderCodes) ? DEFAULT_STRING_SET : prHeaderCodes;
    }

    public void setPoHeaderCodes(Set<String> poHeaderCodes) {
        this.poHeaderCodes = ObjectUtils.isEmpty(poHeaderCodes) ? DEFAULT_STRING_SET : poHeaderCodes;
    }

    public void setGrHeaderCodes(Set<String> grHeaderCodes) {
        this.grHeaderCodes = ObjectUtils.isEmpty(grHeaderCodes) ? DEFAULT_STRING_SET : grHeaderCodes;
    }

}
