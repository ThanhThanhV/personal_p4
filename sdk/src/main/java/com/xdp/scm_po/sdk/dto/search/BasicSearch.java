package com.xdp.scm_po.sdk.dto.search;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc tìm kiếm cơ sở; code được ưu tiên, ID là dự phòng")
public class BasicSearch {

    // ===== Default constants =====
    @Schema(description = "Thông tin default_string")
    protected static final String DEFAULT_STRING = "#";

    @Schema(description = "Thông tin default_long")
    protected static final Long DEFAULT_LONG = -1L;

    @Schema(description = "Thông tin default_int")
    protected static final Integer DEFAULT_INT = -1;

    @Schema(description = "Thông tin default_string_set")
    protected static final Set<String> DEFAULT_STRING_SET = Set.of(DEFAULT_STRING);

    @Schema(description = "Thông tin default_long_set")
    protected static final Set<Long> DEFAULT_LONG_SET = Set.of(DEFAULT_LONG);

    @Schema(description = "ID default_int_set")
    protected static final Set<Integer> DEFAULT_INT_SET = Set.of(DEFAULT_INT);

    @Builder.Default
    @Schema(description = "Mảng IDs (tự động loại bỏ giá trị sentinel -1L, null hoặc <= 0 nếu bị trộn lẫn)")
    Set<Long> ids = DEFAULT_LONG_SET;

    @Builder.Default
    @Schema(description = "Mảng từ khóa / mã (tự động loại bỏ giá trị sentinel '#', null hoặc rỗng nếu bị trộn lẫn)")
    @JsonProperty("codes")
    @JsonAlias({"codes"})
    Set<String> codes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID mặt hàng; chỉ dùng khi không có itemCode", example = "3001")
    Long itemId = DEFAULT_LONG;

    @Builder.Default
    @Schema(description = "Mã mặt hàng, được ưu tiên khi tìm kiếm", example = "ITEM-001")
    String itemCode = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "ID site; chỉ dùng khi không có siteCode", example = "1001")
    Long siteId = DEFAULT_LONG;

    @Builder.Default
    @Schema(description = "Mã site, được ưu tiên khi tìm kiếm", example = "SITE_A")
    String siteCode = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "ID kho; chỉ dùng khi không có warehouseCode", example = "2001")
    Long warehouseId = DEFAULT_LONG;

    @Builder.Default
    @Schema(description = "Mã kho, được ưu tiên khi tìm kiếm", example = "WH_01")
    String warehouseCode = DEFAULT_STRING;

    // Tìm kiếm theo mã giao dịch, mã hóa đơn , số chứng từ
    @Builder.Default
    @Schema(description = "Thông tin keyword")
    String keyword = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Trạng thái status")
    Integer status = DEFAULT_INT;

    @Builder.Default
    @Schema(description = "ID site codes")
    Set<String> siteCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã warehouse codes")
    Set<String> warehouseCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã item codes")
    Set<String> itemCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID code")
    String code = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Tên name")
    String name = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Thông tin type")
    String type = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Danh sách loại chứng từ; tự loại bỏ khoảng trắng đầu/cuối từng mã")
    Set<String> types = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã trans codes")
    Set<String> transCodes = DEFAULT_STRING_SET;

    // 0: Viec toi yeu cau, 1: Viec toi phai lam, 2: Viec toi da hoan thanh
    @Builder.Default
    @Schema(description = "Trạng thái status work")
    Integer statusWork = DEFAULT_INT;

    @Builder.Default
    @Schema(description = "ID statuses")
    Set<Integer> statuses = DEFAULT_INT_SET;

    @Builder.Default
    @Schema(description = "Thông tin creators")
    Set<String> creators = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã pr header codes")
    Set<String> prHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID po header codes")
    Set<String> poHeaderCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "Mã gr header codes")
    Set<String> grHeaderCodes = DEFAULT_STRING_SET;

    @Schema(description = "Ngày hoặc thời điểm from date")
    Instant fromDate;

    @Schema(description = "Ngày hoặc thời điểm to date")
    Instant toDate;

    @Builder.Default
    @Schema(description = "ID remaining stock")
    boolean remainingStock = false;

    public String getKeyword() {
        return (keyword == null || keyword.isEmpty()) ? DEFAULT_STRING : keyword.toLowerCase();
    }

    public Integer getStatus() {
        return status == null ? DEFAULT_INT : status;
    }

    public Long getItemId() {
        return itemId == null ? DEFAULT_LONG : itemId;
    }

    public String getItemCode() {
        return normalizeCode(itemCode);
    }

    public Long getSiteId() {
        return siteId == null ? DEFAULT_LONG : siteId;
    }

    public String getSiteCode() {
        return normalizeCode(siteCode);
    }

    public Long getWarehouseId() {
        return warehouseId == null ? DEFAULT_LONG : warehouseId;
    }

    public String getWarehouseCode() {
        return normalizeCode(warehouseCode);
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

    public void setItemId(Long itemId) {
        this.itemId = itemId == null ? DEFAULT_LONG : itemId;
    }

    public void setItemCode(String itemCode) {
        this.itemCode = normalizeCode(itemCode);
    }

    public void setSiteId(Long siteId) {
        this.siteId = siteId == null ? DEFAULT_LONG : siteId;
    }

    public void setSiteCode(String siteCode) {
        this.siteCode = normalizeCode(siteCode);
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId == null ? DEFAULT_LONG : warehouseId;
    }

    public void setWarehouseCode(String warehouseCode) {
        this.warehouseCode = normalizeCode(warehouseCode);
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
        this.types = ObjectUtils.isEmpty(types) ? DEFAULT_STRING_SET : types.stream()
                .map(type -> type == null ? null : type.trim())
                .collect(Collectors.toSet());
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

    public Set<Long> getIds() {
        return ObjectUtils.isEmpty(ids) ? DEFAULT_LONG_SET : ids;
    }

    public void setIds(Set<Long> ids) {
        this.ids = ObjectUtils.isEmpty(ids) ? DEFAULT_LONG_SET : ids;
    }

    public Set<String> getCodes() {
        if (codes == null) {
            return DEFAULT_STRING_SET;
        }
        return codes;
    }

    public void setCodes(Set<String> codes) {
        this.codes = ObjectUtils.isEmpty(codes) ? DEFAULT_STRING_SET : codes;
    }

    private String normalizeCode(String value) {
        return value == null || value.isBlank() ? DEFAULT_STRING : value.trim();
    }
}
