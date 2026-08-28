package com.xdp.po.stavian.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.model.StaPoHeaderExt;
import com.xdp.po.stavian.repository.StaPoHeaderExtRepo;
import com.xdp.po.stavian.utils.StavianConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Slf4j
public class StaPoHeaderExtService {

    @Autowired
    private StaPoHeaderExtRepo repo;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, Long poHeaderId) {
        repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId).ifPresent(existing -> {
            throw new BusinessException(StavianConstants.ValidationCode.sta_po_header_ext_already_exists);
        });
    }

    @Transactional
    public StaPoHeaderExt create(RequestContext context, Long poHeaderId, StaPoHeaderExtRequest request) {
        checkExists(context, poHeaderId);
        return repo.save(StaPoHeaderExt.of(context, poHeaderId, request));
    }

    @Transactional
    public StaPoHeaderExt update(RequestContext context, Long id, StaPoHeaderExtRequest request) {
        StaPoHeaderExt entity = findById(context, id);
        entity.updateFrom(context, request);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public StaPoHeaderExt findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(StaPoHeaderExt.class, id));
    }

    @Transactional(readOnly = true)
    public StaPoHeaderExt findByPoHeaderId(RequestContext context, Long poHeaderId) {
        return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
                .orElseThrow(() -> new EntityNotFoundException(StaPoHeaderExt.class, poHeaderId));
    }

    /**
     * Upsert: cập nhật nếu đã tồn tại, tạo mới nếu chưa có.
     * Dùng cho hook afterSave() của StavianPoHeaderExtension.
     */
    @Transactional
    public StaPoHeaderExt upsert(RequestContext context, Long poHeaderId, StaPoHeaderExtRequest request) {
        return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
                .map(existing -> {
                    existing.updateFrom(context, request);
                    return repo.save(existing);
                })
                .orElseGet(() -> create(context, poHeaderId, request));
    }

    /**
     * Validate term thuộc version — stub (return true) cho đến khi MDM sẵn sàng.
     * TODO Phase 6: gọi ExecuteMdService.getIncotermTermsByVersion(versionId) → check termId trong list.
     */
    public boolean isTermBelongToVersion(Long termId, Long versionId) {
        return true;
    }

    /**
     * Trả về extData dạng Map để nhúng vào PoHeaderDTO.extData khi GET PO.
     * Trả Map.of() nếu không có dòng ext (Core tenant hoặc chưa lưu ext).
     */
    @Transactional(readOnly = true)
    public Map<String, Object> findExtraFieldsAsMap(RequestContext context, Long poHeaderId) {
        return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("originPointId",      e.getOriginPointId());
                    m.put("destinationPointId", e.getDestinationPointId());
                    m.put("incotermVersionId",  e.getIncotermVersionId());
                    m.put("incotermTermId",     e.getIncotermTermId());
                    m.put("purchaserId",        e.getPurchaserId());
                    m.put("paymentMethodId",    e.getPaymentMethodId());
                    return m;
                })
                .orElse(Map.of());
    }
}
