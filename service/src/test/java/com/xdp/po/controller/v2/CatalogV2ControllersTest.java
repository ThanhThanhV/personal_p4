package com.xdp.po.controller.v2;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.CategoryDTO;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.md.sdk.dto.record.CategoryRecords;
import com.xdp.md.sdk.dto.request.CategoryRequests;
import com.xdp.md.sdk.dto.scm.PurGroupDTO;
import com.xdp.md.sdk.dto.scm.PurOrgDTO;
import com.xdp.md.sdk.shared.CategorySharedService;
import com.xdp.md.sdk.shared.PurGroupSharedService;
import com.xdp.md.sdk.shared.PurOrgSharedService;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.integration.MdPoCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogV2ControllersTest {

    @Mock
    private CategorySharedService categorySharedService;
    @Mock
    private PurOrgSharedService purOrgSharedService;
    @Mock
    private PurGroupSharedService purGroupSharedService;
    @Mock
    private MdPoCatalog mdPoCatalog;

    private PurTypeV2Controller purTypeV2Controller;
    private DeliveryTermsV2Controller deliveryTermsV2Controller;
    private PurOrgV2Controller purOrgV2Controller;
    private PurGroupV2Controller purGroupV2Controller;

    @BeforeEach
    void setUp() {
        purTypeV2Controller = new PurTypeV2Controller(categorySharedService, mdPoCatalog);
        deliveryTermsV2Controller = new DeliveryTermsV2Controller(categorySharedService, mdPoCatalog);
        purOrgV2Controller = new PurOrgV2Controller(purOrgSharedService, mdPoCatalog);
        purGroupV2Controller = new PurGroupV2Controller(purGroupSharedService, mdPoCatalog);
    }

    @Test
    void testPurTypeV2Controller_CreateAndSearch() {
        CategoryDetailsDTO detailsDTO = new CategoryDetailsDTO();
        detailsDTO.setId(100L);
        detailsDTO.setType("pur-type");
        detailsDTO.setCode("TYPE01");
        detailsDTO.setName("Mua nội địa");

        when(categorySharedService.createCategory(eq(137L), eq("test_user"), any(CategoryRequests.SaveRequest.class)))
                .thenReturn(detailsDTO);

        CategoryDTO request = new CategoryDTO();
        request.setCode("TYPE01");
        request.setName("Mua nội địa");

        ResponseEntity<?> response = purTypeV2Controller.create(137L, "test_user", request);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();

        CategoryRecords.PageRecord page = new CategoryRecords.PageRecord(List.of(detailsDTO), 1L, 0, 50);
        when(categorySharedService.search(eq(137L), eq("test_user"), any(CategoryRequests.SearchRequest.class)))
                .thenReturn(page);

        ResponseEntity<?> searchResp = purTypeV2Controller.search(137L, "test_user", new BasicSearch(), PageRequest.of(0, 50));
        assertThat(searchResp.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void testDeliveryTermsV2Controller_GetByIdAndCodes() {
        CategoryDetailsDTO detailsDTO = new CategoryDetailsDTO();
        detailsDTO.setId(200L);
        detailsDTO.setType("pur-delivery");
        detailsDTO.setCode("CIF");
        detailsDTO.setName("Giao hàng CIF");

        when(categorySharedService.getDetails(137L, "test_user", 200L)).thenReturn(detailsDTO);

        ResponseEntity<?> getResp = deliveryTermsV2Controller.getById(137L, "test_user", 200L);
        assertThat(getResp.getStatusCode().is2xxSuccessful()).isTrue();

        when(mdPoCatalog.purDeliveriesByCodes(any(RequestContext.class), eq(Set.of("CIF"))))
                .thenReturn(Map.of("CIF", detailsDTO));

        ResponseEntity<?> byCodesResp = deliveryTermsV2Controller.getByCodes(137L, "test_user", Set.of("CIF"));
        assertThat(byCodesResp.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void testPurOrgV2Controller_CrudAndList() {
        PurOrgDTO orgDTO = PurOrgDTO.builder()
                .id(300L)
                .code("ORG_01")
                .name("Phòng Thu Mua")
                .companyId(137L)
                .build();

        when(purOrgSharedService.getById(137L, "test_user", 300L)).thenReturn(orgDTO);
        ResponseEntity<?> getResp = purOrgV2Controller.getById(137L, "test_user", 300L);
        assertThat(getResp.getStatusCode().is2xxSuccessful()).isTrue();

        when(purOrgSharedService.list(eq(137L), eq("test_user"), nullable(String.class), anyInt()))
                .thenReturn(List.of(orgDTO));
        ResponseEntity<?> listResp = purOrgV2Controller.getList(137L, "test_user", new BasicSearch());
        assertThat(listResp.getStatusCode().is2xxSuccessful()).isTrue();
    }

    @Test
    void testPurGroupV2Controller_CrudAndListByUser() {
        PurGroupDTO groupDTO = PurGroupDTO.builder()
                .id(400L)
                .code("GRP_01")
                .name("Nhóm Mua Hóa Chất")
                .companyId(137L)
                .purchaseTypes(List.of("centralized"))
                .build();

        when(purGroupSharedService.getById(137L, "test_user", 400L)).thenReturn(groupDTO);
        ResponseEntity<?> getResp = purGroupV2Controller.getById(137L, "test_user", 400L);
        assertThat(getResp.getStatusCode().is2xxSuccessful()).isTrue();

        when(purGroupSharedService.list(eq(137L), eq("test_user"), nullable(String.class), anyInt()))
                .thenReturn(List.of(groupDTO));
        ResponseEntity<?> listResp = purGroupV2Controller.getList(137L, "test_user", new BasicSearch());
        assertThat(listResp.getStatusCode().is2xxSuccessful()).isTrue();

        when(purGroupSharedService.getListByUser(137L, "test_user")).thenReturn(List.of(groupDTO));
        ResponseEntity<?> userResp = purGroupV2Controller.getListByUser(137L, "test_user");
        assertThat(userResp.getStatusCode().is2xxSuccessful()).isTrue();
    }
}

