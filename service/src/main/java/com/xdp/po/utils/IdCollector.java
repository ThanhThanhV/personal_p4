package com.xdp.po.utils;

import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class IdCollector extends com.xdp.scm_inv.sdk.utils.IdCollector {

    final Set<String> purTypeCodes = ConcurrentHashMap.newKeySet();

    final Set<Long> purTypeIds = ConcurrentHashMap.newKeySet();

    final Set<Long> purGroupIds = ConcurrentHashMap.newKeySet();

    final Set<Long> purOrgIds = ConcurrentHashMap.newKeySet();

    final Set<Long> orgIds = ConcurrentHashMap.newKeySet();

    final Set<Long> empIds = ConcurrentHashMap.newKeySet();

    final Set<String> supplierCodes = ConcurrentHashMap.newKeySet();

    final Set<String> taxCodes = ConcurrentHashMap.newKeySet();

    final Set<String> termCodes = ConcurrentHashMap.newKeySet();

    final Set<String> deliveryTermCodes = ConcurrentHashMap.newKeySet();

    final Set<String> userIds = ConcurrentHashMap.newKeySet();

    final List<InfoExchangeDTO> exchangeDTOs = new CopyOnWriteArrayList<>();

    public void addPurTypeCode(String code) {
        if (ObjectUtils.isNotEmpty(code)) purTypeCodes.add(code);
    }

    public void addPurTypeId(Long id) {
        if (ObjectUtils.isNotEmpty(id)) purTypeIds.add(id);
    }

    public void addPurGroupId(Long id) {
        if (ObjectUtils.isNotEmpty(id)) purGroupIds.add(id);
    }

    public void addPurOrgId(Long id) {
        if (ObjectUtils.isNotEmpty(id)) purOrgIds.add(id);
    }

    public void addOrgId(Long id) {
        if (ObjectUtils.isNotEmpty(id)) orgIds.add(id);
    }

    public void addEmpId(Long id) {
        if (ObjectUtils.isNotEmpty(id)) empIds.add(id);
    }

    public void addSupplierCode(String code) {
        if (ObjectUtils.isNotEmpty(code)) supplierCodes.add(code);
    }

    public void addTaxCode(String code) {
        if (ObjectUtils.isNotEmpty(code)) taxCodes.add(code);
    }

    public void addTermCode(String code) {
        if (ObjectUtils.isNotEmpty(code)) termCodes.add(code);
    }

    public void addDeliveryTermCode(String code) {
        if (ObjectUtils.isNotEmpty(code)) deliveryTermCodes.add(code);
    }

    public void addUserId(String id) {
        if (ObjectUtils.isNotEmpty(id)) userIds.add(id);
    }

    public void addInfoExchange(InfoExchangeDTO dto) {
        if (ObjectUtils.isNotEmpty(dto)) exchangeDTOs.add(dto);
    }

}
