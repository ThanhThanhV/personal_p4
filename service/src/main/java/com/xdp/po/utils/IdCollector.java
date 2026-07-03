package com.xdp.po.utils;

import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class IdCollector extends com.xdp.scm_inv.sdk.utils.IdCollector {

    final Set<String> purTypeCodes = new HashSet<>();
    final Set<Long> purTypeIds = new HashSet<>();
    final Set<Long> purGroupIds = new HashSet<>();
    final Set<Long> purOrgIds = new HashSet<>();

    // ORG / HR
    final Set<Long> orgIds = new HashSet<>();
    final Set<Long> empIds = new HashSet<>();

    // PARTNER
    final Set<String> supplierCodes = new HashSet<>();

    // FINANCE
    final Set<String> taxCodes = new HashSet<>();
    final Set<String> termCodes = new HashSet<>();
    final Set<String> deliveryTermCodes = new HashSet<>();

    // USER
    final Set<String> userIds = new HashSet<>();

    // INFO EXCHANGE
    final List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();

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

    public void merge(IdCollector other) {
        if (other == null) return;

        // ===== CORE IDS =====
        this.recordIds.addAll(other.recordIds);
        this.locationCodes.addAll(other.locationCodes);
        this.itemCodes.addAll(other.itemCodes);
        this.warehouseCodes.addAll(other.warehouseCodes);
        this.siteCodes.addAll(other.siteCodes);

        // ===== CODE =====
        this.refCodes.addAll(other.refCodes);
        this.transCodes.addAll(other.transCodes);

        // ===== DATE =====
        this.dates.addAll(other.dates);

        // ===== PURCHASE =====
        this.purTypeCodes.addAll(other.purTypeCodes);
        this.purTypeIds.addAll(other.purTypeIds);
        this.purGroupIds.addAll(other.purGroupIds);
        this.purOrgIds.addAll(other.purOrgIds);

        // ===== ORG / HR =====
        this.orgIds.addAll(other.orgIds);
        this.empIds.addAll(other.empIds);

        // ===== PARTNER =====
        this.supplierCodes.addAll(other.supplierCodes);

        // ===== FINANCE =====
        this.taxCodes.addAll(other.taxCodes);
        this.termCodes.addAll(other.termCodes);
        this.deliveryTermCodes.addAll(other.deliveryTermCodes);

        // ===== USER =====
        this.userIds.addAll(other.userIds);

        // ===== INFO EXCHANGE =====
        this.exchangeDTOs.addAll(other.exchangeDTOs);
    }

    public boolean isEmpty() {
        return purTypeCodes.isEmpty()
                && purTypeIds.isEmpty()
                && purGroupIds.isEmpty()
                && purOrgIds.isEmpty()
                && orgIds.isEmpty()
                && empIds.isEmpty()
                && supplierCodes.isEmpty()
                && taxCodes.isEmpty()
                && termCodes.isEmpty()
                && deliveryTermCodes.isEmpty()
                && userIds.isEmpty()
                && exchangeDTOs.isEmpty()
                && recordIds.isEmpty()
                && locationCodes.isEmpty()
                && itemCodes.isEmpty()
                && warehouseCodes.isEmpty()
                && siteCodes.isEmpty()
                && refCodes.isEmpty()
                && transCodes.isEmpty()
                && dates.isEmpty();
    }

    @Override
    public String toString() {
        return """
                IdCollector {
                    recordIds=%s
                    locationCodes=%s
                    itemCodes=%s
                    warehouseCodes=%s
                    siteCodes=%s
                    refCodes=%s
                    transCodes=%s
                    purTypeCodes=%s
                    purTypeIds=%s
                    purGroupIds=%s
                    purOrgIds=%s
                    orgIds=%s
                    empIds=%s
                    supplierCodes=%s
                    taxCodes=%s
                    termCodes=%s
                    deliveryTermCodes=%s
                    userIds=%s
                    exchangeDTOs(size)=%d
                }
                """.formatted(
                recordIds,
                locationCodes,
                itemCodes,
                warehouseCodes,
                siteCodes,
                refCodes,
                transCodes,
                purTypeCodes,
                purTypeIds,
                purGroupIds,
                purOrgIds,
                orgIds,
                empIds,
                supplierCodes,
                taxCodes,
                termCodes,
                deliveryTermCodes,
                userIds,
                exchangeDTOs.size()
        );
    }



}