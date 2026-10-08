package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.request.GrInvSyncConfigRequest;
import com.xdp.po.dto.request.GrInvSyncModeRequest;
import com.xdp.po.model.GrInvSyncConfig;
import com.xdp.po.repository.GrInvSyncConfigRepo;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

import static com.xdp.po.utils.ApplicationConstants.ENTITY_ACTIVE;
import static com.xdp.po.utils.ApplicationConstants.ENTITY_INACTIVE;
import static com.xdp.po.utils.ApplicationConstants.ValidationCode;

/** Quan ly lich auto/thu cong theo company; GR tra lai khi tao, sua va gui duyet. */
@Service
@RequiredArgsConstructor
public class GrInvSyncConfigService {

    private final GrInvSyncConfigRepo repo;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public Page<GrInvSyncConfigDTO> list(RequestContext context, Pageable pageable) {
        if (pageable.isUnpaged() || pageable.getPageSize() > 200 || pageable.getOffset() > Integer.MAX_VALUE) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        // Tra ca lich su/inactive; co effective cho UI nhan biet ban dang ap dung.
        return repo.findByCompanyIdOrderByEffectiveFromDescIdDesc(context.getCompanyId(), pageable)
                .map(config -> config.toDTO(time(context.getRequestTime())));
    }

    @Transactional(readOnly = true)
    public GrInvSyncModeDTO effective(RequestContext context, Instant at) {
        Instant time = time(at == null ? context.getRequestTime() : at);
        GrInvSyncConfig config = current(context, time);
        return config == null ? new GrInvSyncModeDTO(true, time, null)
                : new GrInvSyncModeDTO(config.getSyncAuto(), time, config.getId());
    }

    @Transactional
    public GrInvSyncConfigDTO mode(RequestContext context, GrInvSyncModeRequest request) {
        if (request == null || request.getSyncAuto() == null
                || (request.getDescription() != null && request.getDescription().length() > 500)) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        lockCompany(context);
        Instant now = time(context.getRequestTime());
        GrInvSyncConfig existing = current(context, now);
        if (existing != null && (Objects.equals(existing.getSyncAuto(), request.getSyncAuto())
                || existing.getEffectiveFrom().equals(now))) {
            // Goi lap cung che do khong sinh lich su trung. Cung moc thi sua, khong tao khoang rong.
            existing.setSyncAuto(request.getSyncAuto());
            if (request.getDescription() != null) {
                existing.setDescription(request.getDescription());
            }
            audit(context, existing);
            return repo.save(existing).toDTO(now);
        }

        if (existing != null) {
            // Khep khoang cu [from, now); giu mode/mo ta cu trong lich su.
            existing.setEffectiveTo(now);
            audit(context, existing);
            repo.saveAndFlush(existing);
        }

        List<GrInvSyncConfig> future = repo.next(context.getCompanyId(), ENTITY_ACTIVE, now, PageRequest.of(0, 1));
        GrInvSyncConfigRequest scheduled = new GrInvSyncConfigRequest();
        scheduled.setSyncAuto(request.getSyncAuto());
        scheduled.setDescription(request.getDescription());
        scheduled.setEffectiveFrom(now);

        // Giu lich tuong lai da dat; neu khong co lich tiep theo thi hieu luc vo thoi han.
        scheduled.setEffectiveTo(future.isEmpty() ? null : future.getFirst().getEffectiveFrom());
        checkOverlap(context, -1L, scheduled);
        return repo.save(GrInvSyncConfig.of(context, scheduled)).toDTO(now);
    }

    private GrInvSyncConfig current(RequestContext context, Instant at) {
        List<GrInvSyncConfig> configs = repo.effective(context.getCompanyId(), ENTITY_ACTIVE, at, PageRequest.of(0, 2));
        // Du lieu ngoai API co the sai; khong tu chon mot ban khi hai lich cung hieu luc.
        if (configs.size() > 1) {
            throw new BusinessException(ValidationCode.gr_inventory_sync_config_overlap);
        }

        return configs.isEmpty() ? null : configs.getFirst();
    }

    private void audit(RequestContext context, GrInvSyncConfig config) {
        config.setUpdateBy(context.getRequester());
        config.setModifiedDate(context.getRequestTime());
    }

    @Transactional
    public GrInvSyncConfigDTO create(RequestContext context, GrInvSyncConfigRequest request) {
        normalizePeriod(request);
        validate(request);

        lockCompany(context);
        checkOverlap(context, -1L, request);
        return repo.save(GrInvSyncConfig.of(context, request)).toDTO(time(context.getRequestTime()));
    }

    @Transactional
    public GrInvSyncConfigDTO update(RequestContext context, Long id, GrInvSyncConfigRequest request) {
        normalizePeriod(request);
        validate(request);

        lockCompany(context);
        GrInvSyncConfig config = find(context, id);
        checkOverlap(context, id, request);
        config.update(context, request);
        return repo.save(config).toDTO(time(context.getRequestTime()));
    }

    @Transactional
    public void disable(RequestContext context, Long id) {

        lockCompany(context);
        GrInvSyncConfig config = find(context, id);
        // Giu lich su; GR se doc lai khi sua/gui duyet, GR da gui van giu mode da chot.
        config.setStatus(ENTITY_INACTIVE);
        audit(context, config);
        repo.save(config);
    }

    private GrInvSyncConfig find(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new BusinessException(ValidationCode.gr_inventory_sync_config_not_found));
    }

    private Instant time(Instant value) {
        // timestamptz luu microsecond. Cung precision cho bind/query va hai dau khoang lien ke.
        return value.truncatedTo(ChronoUnit.MICROS);
    }

    private void normalizePeriod(GrInvSyncConfigRequest request) {
        if (request != null) {
            if (request.getEffectiveFrom() != null) {
                request.setEffectiveFrom(time(request.getEffectiveFrom()));
            }
            if (request.getEffectiveTo() != null) {
                request.setEffectiveTo(time(request.getEffectiveTo()));
            }
        }
    }

    private void validate(GrInvSyncConfigRequest request) {
        if (request == null || request.getSyncAuto() == null || request.getEffectiveFrom() == null
                || (request.getStatus() != null && !Objects.equals(request.getStatus(), ENTITY_ACTIVE)
                    && !Objects.equals(request.getStatus(), ENTITY_INACTIVE))
                || (request.getDescription() != null && request.getDescription().length() > 500)) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        if (request.getEffectiveTo() != null && !request.getEffectiveTo().isAfter(request.getEffectiveFrom())) {
            throw new BusinessException(ValidationCode.gr_inventory_sync_config_invalid_period);
        }
    }

    private void checkOverlap(RequestContext context, Long excludedId, GrInvSyncConfigRequest request) {
        if (!Objects.equals(request.getStatus(), ENTITY_INACTIVE)
                && repo.overlaps(context.getCompanyId(), ENTITY_ACTIVE, excludedId,
                    request.getEffectiveFrom(), request.getEffectiveTo())) {
            throw new BusinessException(ValidationCode.gr_inventory_sync_config_overlap);
        }
    }

    private void lockCompany(RequestContext context) {
        // Khoa ca khi company chua co dong cau hinh, chan hai request cung tao lich chong nhau.
        // Day la database PO so huu; khoa duoc nha sau commit/rollback, khong can bang/job rieng.
        entityManager.createNativeQuery("""
                SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(
                    concat('gr-inventory-sync-config:', CAST(:cid AS text)), 0))
                """).setParameter("cid", context.getCompanyId()).getSingleResult();
    }
}
