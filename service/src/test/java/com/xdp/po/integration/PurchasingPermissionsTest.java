package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.PurGroupDTO;
import com.xdp.md.sdk.dto.PurOrgDTO;
import com.xdp.md.sdk.dto.PurOrgByUserDTO;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.service.PurOrgService;
import org.springframework.test.util.ReflectionTestUtils;
import com.xdp.po.model.PurGroup;
import com.xdp.po.repository.PurGroupRepo;
import com.xdp.po.repository.PurOrgRepo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PurchasingPermissionsTest {

    private final RequestContext context = RequestContext.of(137L, "alice");

    private final MdPoCatalog catalog = mock(MdPoCatalog.class);

    private final PurGroupRepo groups = mock(PurGroupRepo.class);

    private final PurOrgRepo orgs = mock(PurOrgRepo.class);

    private final PurchasingIdentityResolver resolver = new PurchasingIdentityResolver(catalog, orgs, groups);

    private PurGroupDTO group(String role, String permission) {
        return PurGroupDTO.builder().id(20L).companyId(137L).code("G1").status(1)
                .involves(Map.of(role, List.of("alice"))).permission(permission)
                .orgs(List.of(30L, 31L, 32L)).purchaseTypes(List.of("centralized", "decentralized")).build();
    }

    private void source(PurGroupDTO group) {
        when(catalog.purGroupsByUser(context)).thenReturn(List.of(group));
        when(catalog.purOrgsByIds(eq(context), any())).thenReturn(Map.of(
                30L, PurOrgDTO.builder().id(30L).companyId(137L).status(1).orgs(List.of(100L)).build(),
                31L, PurOrgDTO.builder().id(31L).companyId(137L).status(0).orgs(List.of(101L)).build()));
        when(groups.findByCompanyIdAndCodeIn(137L, Set.of("G1")))
                .thenReturn(List.of(PurGroup.builder().id(2L).companyId(137L).code("G1").build()));
    }

    @Test
    void legacyPermissionAdaptersReadMdAndKeepOrganizationGroupAndStructureIds() {
        PurGroupDTO group = group("member", "READ_GROUP");
        when(catalog.purGroupsByUser(context)).thenReturn(List.of(group));
        PurOrgByUserDTO organization = PurOrgByUserDTO.builder().id(30L).purGroupId(20L).orgs(List.of(100L)).build();
        when(catalog.purOrgsByUser(context)).thenReturn(List.of(organization));
        PurGroupService groupService = new PurGroupService();
        ReflectionTestUtils.setField(groupService, "catalog", catalog);
        PurOrgService orgService = new PurOrgService();
        ReflectionTestUtils.setField(orgService, "catalog", catalog);
        assertThat(groupService.getListByUser(context)).extracting(PurGroup::getId).containsExactly(20L);
        assertThat(orgService.getListByUser(context)).containsExactly(organization);
        assertThat(orgService.getListByUser(context).getFirst().getOrgs()).containsExactly(100L);
    }

    @Test
    void adminUsesMdRightsAndIncludesLegacyDocumentIdsButIgnoresMissingInactiveOrganizations() {
        source(group("admin", "READ_ONLY"));
        PurchasingIdentityResolver.Access access = resolver.access(context);
        assertThat(access.readGroupIds()).containsExactlyInAnyOrder(2L, 20L);
        assertThat(access.readOrgIds()).containsExactly(100L);
        assertThat(access.decentralizedOrgIds()).containsExactly(100L);
        assertThat(access.centralizedOrgIds()).containsExactly(100L);
        verify(catalog).purGroupsByUser(context);
        verify(catalog).purOrgsByIds(context, Set.of(30L, 31L, 32L));
        verify(groups, never()).getListByUser(any(), any());
    }

    @Test
    void readOnlyMemberHasMembershipButOnlyOwnDecentralizedDocuments() {
        source(group("member", "READ_ONLY"));
        PurchasingIdentityResolver.Access access = resolver.access(context);
        assertThat(access.groupIds()).containsExactlyInAnyOrder(2L, 20L);
        assertThat(access.readGroupIds()).containsExactly(-2L);
        assertThat(access.readOrgIds()).containsExactly(-2L);
        assertThat(access.decentralizedOrgIds()).containsExactly(-2L);
        assertThat(access.ownDecentralizedOrgIds()).containsExactly(100L);
        assertThat(access.centralizedOrgIds()).containsExactly(100L);
    }

    @Test
    void readGroupAndFiltersUseAuthoritativeGroupAndOrganization() {
        PurGroupDTO group = group("member", "READ_GROUP");
        source(group);
        when(catalog.purGroupsByIds(context, Set.of(20L))).thenReturn(Map.of(20L, group));
        PurOrgDTO org = PurOrgDTO.builder().id(30L).companyId(137L).status(1).orgs(List.of(100L)).build();
        when(catalog.purOrgsByIds(context, Set.of(30L))).thenReturn(Map.of(30L, org));
        PurchasingIdentityResolver.Access access = resolver.access(context, 20L, 30L);
        assertThat(access.decentralizedOrgIds()).containsExactly(100L);
        assertThat(access.selectedOrgIds()).containsExactly(100L);
        assertThat(resolver.access(context, null, null).selectedOrgIds()).containsExactly(100L);
        assertThat(access.selectedOrganizationActive()).isTrue();
        assertThat(resolver.access(context, 999L, 30L).decentralizedOrgIds()).containsExactly(-2L);
    }

    @Test
    void revocationIsVisibleOnNextRequestAndDoesNotReusePoPermissions() {
        source(group("member", "READ_GROUP"));
        when(catalog.purGroupsByUser(context)).thenReturn(List.of(group("member", "READ_GROUP")), List.of());
        assertThat(resolver.groupAccess(context).readGroupIds()).contains(20L, 2L);
        assertThat(resolver.groupAccess(context).readGroupIds()).containsExactly(-2L);
        verify(catalog, never()).purOrgsByIds(any(), any());
    }

    @Test
    void unspecifiedOrganizationKeepsAuthorizedReferenceScopeWithoutGrantingOtherOrganizations() {
        source(group("admin", "READ_ONLY"));
        PurchasingIdentityResolver.Access access = resolver.access(context, -1L, -1L);
        assertThat(access.selectedOrganizationActive()).isTrue();
        assertThat(access.selectedOrgIds()).containsExactly(100L);
        when(catalog.purGroupsByUser(context)).thenReturn(List.of());
        assertThat(resolver.access(context, -1L, -1L).selectedOrgIds()).containsExactly(-2L);
        assertThat(resolver.access(context, -1L, 999L).selectedOrganizationActive()).isFalse();
    }

    @Test
    void providerFailureCannotFallBackToMirrorOrEmptySuccess() {
        IllegalStateException failure = new IllegalStateException("MD unavailable");
        when(catalog.purGroupsByUser(context)).thenThrow(failure);
        assertThatThrownBy(() -> resolver.access(context)).isSameAs(failure);
        verify(groups, never()).findByCompanyIdAndCodeIn(any(), any());
    }

    @Test
    void inactiveOrOtherTenantGroupsCannotGrantAccessAndWildcardRequesterIsRejected() {
        PurGroupDTO inactive = group("admin", "READ_GROUP");
        inactive.setStatus(0);
        PurGroupDTO foreign = group("admin", "READ_GROUP");
        foreign.setCompanyId(999L);
        when(catalog.purGroupsByUser(context)).thenReturn(List.of(inactive, foreign));
        assertThat(resolver.groupAccess(context).groupIds()).containsExactly(-2L);
        assertThatThrownBy(() -> resolver.access(RequestContext.of(137L, "#")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
