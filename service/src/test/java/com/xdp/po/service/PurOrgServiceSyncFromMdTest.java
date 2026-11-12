package com.xdp.po.service;

import com.xdp.po.cache.PurOrgCacheService;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.scm_po.sdk.dto.response.BasePurOrg;
import com.xdp.po.model.PurOrg;
import com.xdp.po.repository.PurOrgRepo;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Test cho luồng nhận đồng bộ PurOrg từ md-service (chiều MD -> PO).
 */
class PurOrgServiceSyncFromMdTest {

    private PurOrgService newService(PurOrgRepo repo, PurOrgCacheService cacheService) {
        PurOrgService service = new PurOrgService();
        PurchasingIdentityResolver identities = mock(PurchasingIdentityResolver.class);
        when(identities.organizations(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        when(identities.organizationParent(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        when(identities.groupParent(any(), any())).thenAnswer(invocation -> invocation.getArgument(1));
        setField(service, "identityResolver", identities);
        setField(service, "repo", repo);
        setField(service, "cacheService", cacheService);
        return service;
    }

    private void setField(Object target, String fieldName, Object value) {
        try {
            Field field = PurOrgService.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private Map<String, Object> mdData(Long id, String code, String type, String name, String description,
                                       Long parentId, List<Long> orgs) {
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("code", code);
        data.put("type", type);
        data.put("name", name);
        data.put("description", description);
        data.put("parentId", parentId);
        data.put("orgs", orgs);
        data.put("status", 1);
        return data;
    }

    @Test
    void syncFromMd_createsNewOrg_whenNotExisting() {
        PurOrgRepo repo = mock(PurOrgRepo.class);
        PurOrgCacheService cache = mock(PurOrgCacheService.class);
        PurOrgService service = newService(repo, cache);

        when(repo.findByCompanyIdAndId(137L, 1001L)).thenReturn(Optional.empty());
        when(repo.findByCompanyIdAndCode(137L, "ORG01")).thenReturn(Optional.empty());
        when(repo.save(any(PurOrg.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(1001L, "ORG01", "centralized", "Đơn vị mua sắm 01", "Mô tả", 0L, List.of(10L, 20L));

        service.syncFromMd(137L, data);

        ArgumentCaptor<PurOrg> captor = ArgumentCaptor.forClass(PurOrg.class);
        verify(repo).save(captor.capture());
        PurOrg saved = captor.getValue();

        assertThat(saved.getId()).isEqualTo(1001L);
        assertThat(saved.getCompanyId()).isEqualTo(137L);
        assertThat(saved.getCode()).isEqualTo("ORG01");
        assertThat(saved.getName()).isEqualTo("Đơn vị mua sắm 01");
        assertThat(saved.getOrgs()).containsExactly(10L, 20L);

        verify(cache).putToCache(eq(137L), any(BasePurOrg.class));
    }

    @Test
    void syncFromMd_updatesOrg_whenExistingAndChanged() {
        PurOrgRepo repo = mock(PurOrgRepo.class);
        PurOrgCacheService cache = mock(PurOrgCacheService.class);
        PurOrgService service = newService(repo, cache);

        PurOrg existing = PurOrg.builder()
                .id(1001L)
                .companyId(137L)
                .code("ORG01")
                .name("Tên cũ")
                .type("centralized")
                .orgs(List.of(10L))
                .status(1)
                .build();

        when(repo.findByCompanyIdAndId(137L, 1001L)).thenReturn(Optional.of(existing));
        when(repo.save(any(PurOrg.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> data = mdData(1001L, "ORG01", "centralized", "Tên mới", "Mô tả mới", 0L, List.of(10L, 20L));

        service.syncFromMd(137L, data);

        verify(repo).save(existing);
        assertThat(existing.getName()).isEqualTo("Tên mới");
        assertThat(existing.getDescription()).isEqualTo("Mô tả mới");
        assertThat(existing.getOrgs()).containsExactly(10L, 20L);

        verify(cache).putToCache(eq(137L), any(BasePurOrg.class));
    }

    @Test
    void syncFromMd_skips_whenNoChange() {
        PurOrgRepo repo = mock(PurOrgRepo.class);
        PurOrgCacheService cache = mock(PurOrgCacheService.class);
        PurOrgService service = newService(repo, cache);

        PurOrg existing = PurOrg.builder()
                .id(1001L)
                .companyId(137L)
                .code("ORG01")
                .name("Tên chuẩn")
                .type("centralized")
                .description("Mô tả")
                .orgs(List.of(10L, 20L))
                .status(1)
                .build();

        when(repo.findByCompanyIdAndId(137L, 1001L)).thenReturn(Optional.of(existing));

        Map<String, Object> data = mdData(1001L, "ORG01", "centralized", "Tên chuẩn", "Mô tả", null, List.of(10L, 20L));

        service.syncFromMd(137L, data);

        verify(repo, never()).save(any());
        verifyNoInteractions(cache);
    }

    @Test
    void syncFromMd_preservesLocalId_whenSameCodeHasDifferentMdId() {
        PurOrgRepo repo = mock(PurOrgRepo.class);
        PurOrgCacheService cache = mock(PurOrgCacheService.class);
        PurOrgService service = newService(repo, cache);

        when(repo.findByCompanyIdAndId(137L, 1001L)).thenReturn(Optional.empty());

        PurOrg conflicting = PurOrg.builder()
                .id(9999L)
                .companyId(137L)
                .code("ORG01")
                .build();
        when(repo.findByCompanyIdAndCode(137L, "ORG01")).thenReturn(Optional.of(conflicting));

        Map<String, Object> data = mdData(1001L, "ORG01", "centralized", "Tên", "Mô tả", 0L, List.of());

        when(repo.save(any(PurOrg.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.syncFromMd(137L, data);

        verify(repo).save(conflicting);
        assertThat(conflicting.getId()).isEqualTo(9999L);
    }
}

