package com.xdp.po.stavian.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.stavian.dto.request.StaPoTransactionExtRequest;
import com.xdp.po.stavian.model.StaPoTransactionExt;
import com.xdp.po.stavian.repository.StaPoTransactionExtRepo;
import com.xdp.po.stavian.utils.StavianConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Slf4j
public class StaPoTransactionExtService {

    @Autowired
    private StaPoTransactionExtRepo repo;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, Long poTransactionId) {
        repo.findByCompanyIdAndPoTransactionId(context.getCompanyId(), poTransactionId).ifPresent(existing -> {
            throw new BusinessException(StavianConstants.ValidationCode.sta_po_transaction_ext_already_exists);
        });
    }

    @Transactional
    public StaPoTransactionExt create(RequestContext context, Long poTransactionId, StaPoTransactionExtRequest request) {
        checkExists(context, poTransactionId);
        return repo.save(StaPoTransactionExt.of(context, poTransactionId, request));
    }

    @Transactional
    public StaPoTransactionExt update(RequestContext context, Long id, StaPoTransactionExtRequest request) {
        StaPoTransactionExt entity = findById(context, id);
        entity.updateFrom(context, request);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public StaPoTransactionExt findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(StaPoTransactionExt.class, id));
    }

    @Transactional(readOnly = true)
    public StaPoTransactionExt findByPoTransactionId(RequestContext context, Long poTransactionId) {
        return repo.findByCompanyIdAndPoTransactionId(context.getCompanyId(), poTransactionId)
                .orElseThrow(() -> new EntityNotFoundException(StaPoTransactionExt.class, poTransactionId));
    }

    /**
     * Upsert: cập nhật nếu đã tồn tại, tạo mới nếu chưa có.
     * Dùng cho hook afterSave() của StavianPoTransactionExtension.
     */
    @Transactional
    public StaPoTransactionExt upsert(RequestContext context, Long poTransactionId, StaPoTransactionExtRequest request) {
        return repo.findByCompanyIdAndPoTransactionId(context.getCompanyId(), poTransactionId)
                .map(existing -> {
                    existing.updateFrom(context, request);
                    return repo.save(existing);
                })
                .orElseGet(() -> create(context, poTransactionId, request));
    }

    /**
     * Trả về extData dạng Map để nhúng vào PoTransactionDTO.extData khi GET PO.
     * Trả Map.of() nếu không có dòng ext (Core tenant hoặc chưa lưu ext).
     */
    @Transactional(readOnly = true)
    public Map<String, Object> findExtraFieldsAsMap(RequestContext context, Long poTransactionId) {
        return repo.findByCompanyIdAndPoTransactionId(context.getCompanyId(), poTransactionId)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("originPointId",      e.getOriginPointId());
                    m.put("destinationPointId", e.getDestinationPointId());
                    m.put("incotermVersionId",  e.getIncotermVersionId());
                    m.put("incotermTermId",     e.getIncotermTermId());
                    m.put("commitmentContractItemId", e.getCommitmentContractItemId());
                    m.put("commitmentContractId",     e.getCommitmentContractId());
                    m.put("salesOrderTransactionId",  e.getSalesOrderTransactionId());
                    return m;
                })
                .orElse(Map.of());
    }

    /**
     * TASK-007946 (Task 8) — đọc nhiều dòng ext cùng lúc theo poTransactionId, dùng để chụp snapshot
     * link cũ (commitmentContractItemId/salesOrderTransactionId) TRƯỚC khi Core ghi đè, cho
     * StavianPoTransactionExtension.validateBatch()/afterSaveBatch().
     */
    @Transactional(readOnly = true)
    public java.util.List<StaPoTransactionExt> findByPoTransactionIds(RequestContext context, java.util.Set<Long> poTransactionIds) {
        if (poTransactionIds == null || poTransactionIds.isEmpty()) {
            return java.util.List.of();
        }
        return repo.findByCompanyIdAndPoTransactionIdIn(context.getCompanyId(), poTransactionIds);
    }
}
