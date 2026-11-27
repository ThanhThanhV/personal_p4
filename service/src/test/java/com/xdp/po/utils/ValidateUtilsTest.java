package com.xdp.po.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.request.CategoryRequest;
import com.xdp.po.service.CategoryService;
import com.xdp.po.service.PurTypeService;
import com.xdp.po.service.DeliveryTermsService;
import com.xdp.po.service.PurOrgService;
import com.xdp.po.service.PurGroupService;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.scm_po.sdk.dto.request.DeliveryTermsRequest;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import com.xdp.scm_po.sdk.dto.request.PurGroupRequest;

import java.util.Set;

class ValidateUtilsTest {

    @ParameterizedTest
    @ValueSource(strings = {"PO.001", "001.02", "A.B_C-1", "A-B"})
    void specialCodesAreOnlyAllowedWhenUnchangedInDatabase(String code) {
        assertThat(ValidateUtils.isValidCode(code)).isFalse();
        assertThatCode(() -> ValidateUtils.validateCode(code, code)).doesNotThrowAnyException();
        assertThatThrownBy(() -> ValidateUtils.validateCode(code, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ValidateUtils.validateCode(code, "OTHER")).isInstanceOf(BusinessException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "A B", "A/B", "Á.01", "A\tB"})
    void legacyCategoryStillRejectsInvalidCodes(String code) {
        assertThat(ValidateUtils.isValidCode(code)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"A.B", "A-B"})
    void categoryImportMustResolveTheStoredCodeBeforeAllowingSpecialCharacters(String code) {
        CategoryService service = new CategoryService();
        CategoryRequest row = CategoryRequest.builder().id(9L).code(code).type("category").name("Name").build();
        assertThat(service.valid(null, true, row, Set.of())).containsKey("code");
        assertThat(service.valid(null, true, row, Set.of(code))).isNull();
        assertThat(service.valid(null, false, row, Set.of(code))).containsKey("code");
    }

    @ParameterizedTest
    @ValueSource(strings = {"A.B", "A-B"})
    void allPurchasingCreateServicesRejectSpecialCodesBeforeWriting(String code) {
        PurTypeDTO type = new PurTypeDTO();
        type.setCode(code);
        type.setName("Name");
        DeliveryTermsRequest delivery = new DeliveryTermsRequest();
        delivery.setCode(code);
        PurOrgRequest org = new PurOrgRequest();
        org.setCode(code);
        org.setName("Name");
        PurGroupRequest group = new PurGroupRequest();
        group.setCode(code);
        group.setName("Name");
        CategoryRequest category = CategoryRequest.builder().code(code).type("category").name("Name").build();
        assertThatThrownBy(() -> new PurTypeService().create(null, type)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new DeliveryTermsService().create(null, delivery)).isInstanceOf(
                BusinessException.class);
        assertThatThrownBy(() -> new PurOrgService().create(null, org)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new PurGroupService().create(null, group)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new CategoryService().create(null, category)).isInstanceOf(BusinessException.class);
    }
}
