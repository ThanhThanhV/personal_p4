package com.xdp.po.stavian.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.stavian.dto.request.StaPoTransactionExtRequest;
import com.xdp.po.stavian.utils.StavianConstants;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

/**
 * Stavian-only: phần mở rộng cấp DÒNG PO (override riêng dòng: điểm xuất/nhận,
 * phiên bản/điều khoản thương mại) — nhân bản kiến trúc {@link StaPoHeaderExt} nhưng
 * khóa theo {@code poTransactionId} thay vì {@code poHeaderId}. Bảng "sta_po_transaction_ext".
 *
 * Liên kết tới PoTransaction qua field {@code poTransactionId} (Long thuần, KHÔNG dùng
 * JPA relation sang com.xdp.po.model.PoTransaction) — cùng lý do với StaPoHeaderExt.
 */
@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(name = "sta_po_transaction_ext", indexes = {
        @Index(name = "sta_po_transaction_ext_idx", columnList = "companyId,poTransactionId", unique = true),
})
@SuperBuilder
@IdClass(Identity.class)
public class StaPoTransactionExt extends PersistableEntity<Long> {

    @Id
    private Long id;

    /** FK logic tới PoTransaction.id ở module service. */
    private Long poTransactionId;

    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;

    /** TASK-007946 (Task 8) — dòng hợp đồng mua (contract_item bên contract-service) đang gắn "Cam kết mua". */
    private Long commitmentContractItemId;
    /** TASK-007946 (Task 8) — hợp đồng cha của commitmentContractItemId; API đọc remainingQty bên
     * contract-service (ContractSharedService.getRemainingByContractAndItem) cần cả contractId lẫn
     * itemId, không tra được chỉ từ contractItemId — nên phải lưu kèm. */
    private Long commitmentContractId;
    /** TASK-007946 (Task 8) — dòng SO (so_transaction bên scm-so-service) đang gắn "Đơn bán hàng". */
    private Long salesOrderTransactionId;

    public static StaPoTransactionExt of(RequestContext context, Long poTransactionId, StaPoTransactionExtRequest dto) {
        Instant now = context.getRequestTime();

        return StaPoTransactionExt.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .poTransactionId(poTransactionId)
                .originPointId(dto.getOriginPointId())
                .destinationPointId(dto.getDestinationPointId())
                .incotermVersionId(dto.getIncotermVersionId())
                .incotermTermId(dto.getIncotermTermId())
                .commitmentContractItemId(dto.getCommitmentContractItemId())
                .commitmentContractId(dto.getCommitmentContractId())
                .salesOrderTransactionId(dto.getSalesOrderTransactionId())
                .createDate(now)
                .modifiedDate(now)
                .status(StavianConstants.ENTITY_ACTIVE)
                .build();
    }

    public void updateFrom(RequestContext context, StaPoTransactionExtRequest dto) {
        this.setOriginPointId(dto.getOriginPointId());
        this.setDestinationPointId(dto.getDestinationPointId());
        this.setIncotermVersionId(dto.getIncotermVersionId());
        this.setIncotermTermId(dto.getIncotermTermId());
        this.setCommitmentContractItemId(dto.getCommitmentContractItemId());
        this.setCommitmentContractId(dto.getCommitmentContractId());
        this.setSalesOrderTransactionId(dto.getSalesOrderTransactionId());
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
