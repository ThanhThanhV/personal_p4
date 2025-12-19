package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Collections;
import java.util.Date;
import java.util.Optional;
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

    // Tìm kiếm theo mã giao dịch, mã hóa đơn , số chứng từ
    @Builder.Default
    String keyword = DEFAULT_STRING;

    @Builder.Default
    Integer status = DEFAULT_INT;

    @Builder.Default
    Long siteId = DEFAULT_LONG;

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
    Set<Integer> taskStatuses = DEFAULT_INT_SET;

    @Builder.Default
    Set<String> creators = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> prHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> poHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> grHeaderCodes = DEFAULT_STRING_SET;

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

    public void setSiteId(Long siteId) {
        this.siteId = siteId == null ? DEFAULT_LONG : siteId;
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

    public void setStatusWork(Integer statusWork) {
        this.statusWork = ObjectUtils.isEmpty(statusWork) ? DEFAULT_INT : statusWork;
        this.taskStatuses = Optional.ofNullable(statusWork)
                .map(this::mapTaskStatus)
                .orElseGet(() ->
                        ObjectUtils.isNotEmpty(taskStatuses) ? taskStatuses : DEFAULT_INT_SET
                );
    }

    private Set<Integer> mapTaskStatus(Integer statusWork) {
        return switch (statusWork) {
            case 1 -> Set.of(0);
            case 2 -> Set.of(1, 3);
            case -1 -> Collections.emptySet();
            default -> Collections.emptySet();
        };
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
