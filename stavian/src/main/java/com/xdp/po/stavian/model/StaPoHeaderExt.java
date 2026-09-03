package com.xdp.po.stavian.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.utils.StavianConstants;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * VÍ DỤ MẪU — phần Stavian-specific của PoHeader (GAP-004/FR-004): POL, POD,
 * phiên bản điều khoản thương mại, điều khoản thương mại. Bảng "sta_po_header_ext".
 *
 * Liên kết tới PoHeader qua field {@code poHeaderId} (Long thuần, KHÔNG dùng JPA
 * relation sang com.xdp.po.model.PoHeader) — lý do xem README.md trong module này.
 */
@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(name = "sta_po_header_ext", indexes = {
        @Index(name = "sta_po_header_ext_idx", columnList = "companyId,poHeaderId", unique = true),
})
@SuperBuilder
@IdClass(Identity.class)
public class StaPoHeaderExt extends PersistableEntity<Long> {

    @Id
    private Long id;

    /** FK logic tới PoHeader.id ở module service. */
    private Long poHeaderId;

    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;

    /** Nhân viên mua hàng (id số HCM, lấy từ EmployeeAutoComplete FE). */
    private Long purchaserId;
    /** Hình thức thanh toán (id md-service-v3-core erp/payment-method). */
    private Long paymentMethodId;

    public static StaPoHeaderExt of(RequestContext context, Long poHeaderId, StaPoHeaderExtRequest dto) {
        Instant now = context.getRequestTime();

        return StaPoHeaderExt.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .poHeaderId(poHeaderId)
                .originPointId(dto.getOriginPointId())
                .destinationPointId(dto.getDestinationPointId())
                .incotermVersionId(dto.getIncotermVersionId())
                .incotermTermId(dto.getIncotermTermId())
                .purchaserId(dto.getPurchaserId())
                .paymentMethodId(dto.getPaymentMethodId())
                .createDate(now)
                .modifiedDate(now)
                .status(StavianConstants.ENTITY_ACTIVE)
                .build();
    }

    public void updateFrom(RequestContext context, StaPoHeaderExtRequest dto) {
        this.setOriginPointId(dto.getOriginPointId());
        this.setDestinationPointId(dto.getDestinationPointId());
        this.setIncotermVersionId(dto.getIncotermVersionId());
        this.setIncotermTermId(dto.getIncotermTermId());
        this.setPurchaserId(dto.getPurchaserId());
        this.setPaymentMethodId(dto.getPaymentMethodId());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
