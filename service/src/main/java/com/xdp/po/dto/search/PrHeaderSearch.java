package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc yêu cầu mua hàng")
public class PrHeaderSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "Thông tin supplier")
    String supplier = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Ngày hoặc thời điểm from request date")
    Instant fromRequestDate = Instant.EPOCH;

    @Schema(description = "ID to request date")
    Instant toRequestDate;

    @Builder.Default
    @Schema(description = "Trạng thái request status")
    String requestStatus = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "ID pur org id")
    Long purOrgId = DEFAULT_LONG;

    @Builder.Default
    @Schema(description = "ID pur group id")
    Long purGroupId = DEFAULT_LONG;

    // UI có thể gửi null cho dropdown chưa chọn; repository dùng -1 để bỏ lọc.
    public Long getPurOrgId() {
        return purOrgId == null ? DEFAULT_LONG : purOrgId;
    }

    public Long getPurGroupId() {
        return purGroupId == null ? DEFAULT_LONG : purGroupId;
    }

    public void setRequestStatus(String requestStatus) {
        this.requestStatus = ObjectUtils.isEmpty(requestStatus) ? DEFAULT_STRING : requestStatus;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }
}
