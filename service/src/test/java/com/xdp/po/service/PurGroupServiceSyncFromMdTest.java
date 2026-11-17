package com.xdp.po.service;

import com.xdp.po.cache.PurGroupCacheService;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.scm_po.sdk.dto.response.BasePurGroup;
import com.xdp.po.model.PurGroup;
import com.xdp.po.repository.PurGroupRepo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Test cho luồng nhận đồng bộ PurGroup từ md-service (xem
 * {@code PurchasingMdSyncHandler}/{@code PurGroupService.syncFromMd}). Trọng tâm:
 * - Tìm bản ghi theo {@code id} (khớp với chiều PO→MD tìm theo {@code id} ở SyncEntityHandler,
 * xem Bug #7 trong tasks/plan.md) — KHÔNG còn tìm theo {@code type+code} như bản trước.
 * - {@code purchaseTypes}/{@code permission} (field chỉ PO quản lý) không bao giờ bị ghi đè.
 * - "changed" check tránh ghi DB thừa khi nhận lại dữ liệu giống hệt hiện tại (round-trip).
 * - Phát hiện/chặn tạo trùng khi {@code id} từ MD chưa tồn tại nhưng {@code code} đã bị chiếm
 * bởi 1 {@code id} khác (dữ liệu cũ bị lệch ID).
 */
class PurGroupServiceSyncFromMdTest {

    private PurGroupService newService(PurGroupRepo repo, PurGroupCacheService cacheService) {
        PurGroupService service = new PurGroupService();
        PurchasingIdentityResolver identities = mock(PurchasingIdentityResolver.class);
        when(identities.organizations(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        when(identities.organizationParent(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        when(identities.groupParent(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        setField(service, "identityResolver", identities);
        setField(service, "repo", repo);
        setField(service, "cacheService", cacheService);
        setField(service, "involveService", mock(InvolveService.class));
        return service;
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            Field field = PurGroupService.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private Map<String, Object> mdData(Long id, String code, String type, String name, String description,
                                       Long parentId, List<Long> orgs, Map<String, List<String>> involves) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("code", code);
        data.put("type", type);
        data.put("name", name);
        data.put("description", description);
        data.put("parentId", parentId);
        data.put("orgs", orgs);
        data.put("involves", involves);
        return data;
    }

    @Test
    void syncFromMd_createsNewRecord_usingMdId_withDefaultPurchaseTypesAndPermission() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.empty());
        when(repo.findByCompanyIdAndCodeIn(1L, Set.of("GRP-001"))).thenReturn(List.of());
        when(repo.save(any(PurGroup.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Nhom mua vat lieu", "mo ta",
                null, List.of(10L, 20L), Map.of("admin", List.of("u1")));

        service.syncFromMd(1L, data);

        ArgumentCaptor<PurGroup> captor = ArgumentCaptor.forClass(PurGroup.class);
        verify(repo).save(captor.capture());
        PurGroup saved = captor.getValue();

        // Ban ghi moi phai dung DUNG id ma MD gui, khong tu sinh Snowflake khac
        assertThat(saved.getId()).isEqualTo(500L);
        assertThat(saved.getCode()).isEqualTo("GRP-001");
        assertThat(saved.getType()).isEqualTo("MATERIAL");
        assertThat(saved.getName()).isEqualTo("Nhom mua vat lieu");
        assertThat(saved.getOrgs()).containsExactly(10L, 20L);
        // Field PO-only phai giu gia tri mac dinh cua entity, KHONG lay tu payload MD (payload cung khong co)
        assertThat(saved.getPurchaseTypes()).isNull();
        assertThat(saved.getPermission()).isEqualTo("READ_ONLY");

        verify(cacheService).putToCache(eq(1L), any(BasePurGroup.class));
    }

    @Test
    void syncFromMd_updatesExistingRecord_foundById_preservesPurchaseTypesAndPermission() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        PurGroup existing = new PurGroup();
        existing.setId(500L);
        existing.setCompanyId(1L);
        existing.setCode("GRP-001");
        existing.setType("MATERIAL");
        existing.setName("Ten cu");
        existing.setDescription("Mo ta cu");
        existing.setPurchaseTypes(List.of("decentralized"));
        existing.setPermission("READ_WRITE");

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.of(existing));
        when(repo.save(any(PurGroup.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Ten moi", "Mo ta moi",
                null, List.of(), Map.of());

        service.syncFromMd(1L, data);

        ArgumentCaptor<PurGroup> captor = ArgumentCaptor.forClass(PurGroup.class);
        verify(repo).save(captor.capture());
        PurGroup saved = captor.getValue();

        assertThat(saved.getName()).isEqualTo("Ten moi");
        assertThat(saved.getDescription()).isEqualTo("Mo ta moi");
        // Field PO-only KHONG duoc doi du payload MD khong gui field nay
        assertThat(saved.getPurchaseTypes()).containsExactly("decentralized");
        assertThat(saved.getPermission()).isEqualTo("READ_WRITE");
    }

    @Test
    void syncFromMd_skipsSave_whenDataUnchanged() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        PurGroup existing = new PurGroup();
        existing.setId(500L);
        existing.setCompanyId(1L);
        existing.setCode("GRP-001");
        existing.setType("MATERIAL");
        existing.setName("Ten khong doi");
        existing.setDescription("Mo ta khong doi");
        existing.setParentId(null);
        existing.setOrgs(List.of());
        existing.setInvolves(Map.of());
        existing.setPurchaseTypes(List.of("centralized"));
        existing.setPermission("READ_ONLY");

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.of(existing));

        // payload giong het du lieu hien tai - mo phong round-trip PO -> MD -> PO da biet truoc
        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Ten khong doi", "Mo ta khong doi",
                null, List.of(), Map.of());

        service.syncFromMd(1L, data);

        verify(repo, never()).save(any(PurGroup.class));
        verifyNoInteractions(cacheService);
    }

    @Test
    void syncFromMd_updatesStatus_whenOnlyStatusChanges() {
        // Bug da fix: vo hieu hoa tren MD chi doi status, cac field khac giu nguyen - truoc day
        // applyMdFields khong so sanh status nen "changed" luon false va PO khong bao gio nhan
        // duoc trang thai moi.
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        PurGroup existing = new PurGroup();
        existing.setId(500L);
        existing.setCompanyId(1L);
        existing.setCode("GRP-001");
        existing.setType("MATERIAL");
        existing.setName("Ten khong doi");
        existing.setDescription("Mo ta khong doi");
        existing.setOrgs(List.of());
        existing.setInvolves(Map.of());
        existing.setStatus(1);

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.of(existing));
        when(repo.save(any(PurGroup.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Ten khong doi", "Mo ta khong doi",
                null, List.of(), Map.of());
        data.put("status", 0);

        service.syncFromMd(1L, data);

        ArgumentCaptor<PurGroup> captor = ArgumentCaptor.forClass(PurGroup.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(0);
    }

    @Test
    void syncFromMd_skips_whenCodeMissing() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        Map<String, Object> data = mdData(500L, null, "MATERIAL", "Ten", "Mo ta", null, List.of(), Map.of());

        service.syncFromMd(1L, data);

        verifyNoInteractions(repo);
        verifyNoInteractions(cacheService);
    }

    @Test
    void syncFromMd_skips_whenIdMissing() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        Map<String, Object> data = mdData(null, "GRP-001", "MATERIAL", "Ten", "Mo ta", null, List.of(), Map.of());

        service.syncFromMd(1L, data);

        verifyNoInteractions(repo);
        verifyNoInteractions(cacheService);
    }

    @Test
    void syncFromMd_preservesLocalId_whenSameCodeHasDifferentMdId() {
        // Mo phong du lieu cu bi lech ID (xem Bug #7): PO da co 1 ban ghi voi code=GRP-001
        // nhung id khac (999L) voi id MD dang gui (500L). KHONG duoc tao them ban ghi trung
        // code - chi log canh bao va bo qua.
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        PurGroup conflicting = new PurGroup();
        conflicting.setId(999L);
        conflicting.setCompanyId(1L);
        conflicting.setCode("GRP-001");
        conflicting.setType("MATERIAL");

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.empty());
        when(repo.findByCompanyIdAndCodeIn(1L, Set.of("GRP-001"))).thenReturn(List.of(conflicting));

        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Ten moi", "Mo ta moi",
                null, List.of(), Map.of());

        when(repo.save(any(PurGroup.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.syncFromMd(1L, data);

        verify(repo).save(conflicting);
        assertThat(conflicting.getId()).isEqualTo(999L);
    }

    @Test
    void syncFromMd_syncsPurchaseTypes_whenProvidedInMdPayload() {
        PurGroupRepo repo = mock(PurGroupRepo.class);
        PurGroupCacheService cacheService = mock(PurGroupCacheService.class);
        PurGroupService service = newService(repo, cacheService);

        PurGroup existing = new PurGroup();
        existing.setId(500L);
        existing.setCompanyId(1L);
        existing.setCode("GRP-001");
        existing.setType("MATERIAL");
        existing.setName("Nhom mua");
        existing.setPurchaseTypes(List.of("centralized"));

        when(repo.findByCompanyIdAndId(1L, 500L)).thenReturn(Optional.of(existing));
        when(repo.save(any(PurGroup.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(500L, "GRP-001", "MATERIAL", "Nhom mua", null,
                null, List.of(), Map.of());
        data.put("purchaseTypes", List.of("centralized", "decentralized"));

        service.syncFromMd(1L, data);

        ArgumentCaptor<PurGroup> captor = ArgumentCaptor.forClass(PurGroup.class);
        verify(repo).save(captor.capture());
        PurGroup saved = captor.getValue();

        assertThat(saved.getPurchaseTypes()).containsExactly("centralized", "decentralized");
    }
}
