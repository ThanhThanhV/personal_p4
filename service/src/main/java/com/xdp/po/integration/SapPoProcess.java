package com.xdp.po.integration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.model.PoHeader;
import com.xdp.po.repository.PoTransactionRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Publishes a PO to the SAP connector on approval (CREATE), mirroring {@link InventoryProcess}. The
 * connector ({@code sap-integration-service}) consumes this off {@code scm-po-service-sap-po-sync},
 * resolves the FK ids → SAP codes, and calls {@code CREATE_PURCHASE_ORDER}.
 *
 * <p><b>⚠ UNVERIFIED — could not compile here</b> (this machine has no gradle-wrapper jar and no Nexus
 * creds for the SDK artifacts). Getter names below are best-effort from the {@code PoHeader}/{@code
 * PoTransactionDTO} fields; <b>confirm + compile-check before merge</b>, especially the {@code TODO}
 * fields (companyCode/picPurchase/fixExchangeRate/incoterm/incotermVersion/pol/pod/paymentMethod/valuationType/itemNo).
 * The payload keys MUST stay aligned with the connector's {@code PoSyncEvent} contract.
 *
 * <p>UPDATE (UPDATE_PURCHASE_ORDER) is intentionally NOT hooked yet: it needs the SAP EBELN written back
 * onto the CRM PO first (the create write-back is still a placeholder, P2.4). {@link #syncOnUpdate} is
 * here for when that lands.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SapPoProcess {

    @Value("${nspace.publish-handler.topic-sync.sap.po:scm-po-service-sap-po-sync}")
    String sapPoTopic;

    private static final DateTimeFormatter YYYYMMDD =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final EventPublish eventPublish;
    private final PoTransactionRepo poTransactionRepo;

    /** PO just approved → SAP CREATE_PURCHASE_ORDER. */
    public void syncOnApproval(RequestContext context, PoHeader header) {
        publish(context, header, "CREATE", null);
    }

    /** Approved PO changed → SAP UPDATE_PURCHASE_ORDER (sapPoNumber = the EBELN held on the CRM PO). */
    public void syncOnUpdate(RequestContext context, PoHeader header, String sapPoNumber) {
        publish(context, header, "UPDATE", sapPoNumber);
    }

    private void publish(RequestContext context, PoHeader header, String action, String poNumber) {
        try {
            List<PoTransactionDTO> transactions = poTransactionRepo
                    .getPoTransactionDTOsBy(context.getCompanyId(), header.getId(), Set.of(-1L), Set.of(-1L), -1)
                    .toList();

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("action", action);
            payload.put("poNumber", poNumber);
            payload.put("header", headerPayload(header));
            payload.put("items", itemPayloads(transactions));

            eventPublish.publish(
                    sapPoTopic, context.getCompanyId(),
                    EventRequest.builder()
                            .companyId(context.getCompanyId())
                            .event(PoHeader.class.getSimpleName())
                            .payload(payload)
                            .build());
            log.info("---> SAP PO sync published ---> action: {}, po: {}", action, header.getCode());
        } catch (Exception e) {
            log.error("---> SAP PO sync error ---> action: {}, po: {}", action, header.getCode(), e);
        }
    }

    /** PoHeader → connector PoSyncEvent.Header keys (ids stay ids; the connector resolves them). */
    private Map<String, Object> headerPayload(PoHeader h) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", h.getCode());                  // → UNSEZ
        m.put("poType", h.getType());                // → BSART
        m.put("supplier", h.getSupplier());          // → LIFNR (code)
        m.put("docDate", fmt(h.getOrderRequestDate()));
        m.put("purOrgId", h.getPurOrgId());          // connector resolves → EKORG
        m.put("purGroupId", h.getPurGroupId());      // connector resolves → EKGRP
        m.put("currency", h.getCurrency());
        m.put("exchangeRate", str(h.getExchangeRate()));
        m.put("paymentTerm", h.getPaymentTerm());
        m.put("incoterm", h.getDeliveryTerms());     // TODO confirm: deliveryTerms == incoterm?
        // TODO confirm getters: companyCode (BUKRS), picPurchase, fixExchangeRate, incotermVersion, pol, pod, paymentMethod
        return m;
    }

    /** PoTransactionDTO → connector PoSyncEvent.Item keys. */
    private List<Map<String, Object>> itemPayloads(List<PoTransactionDTO> txns) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PoTransactionDTO t : txns) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("materialCode", t.getItemCode());  // → MATNR (code)
            m.put("quantity", str(t.getQuantity()));
            m.put("unit", t.getUnit());
            m.put("deliveryDate", fmt(t.getPromiseDate()));
            m.put("netPrice", str(t.getUnitCost()));
            m.put("siteCode", t.getSiteCode());          // connector resolves → WERKS
            m.put("warehouseCode", t.getWarehouseCode());// connector resolves → LGORT
            m.put("taxCode", t.getTaxType());
            // TODO confirm getters: itemNo (EBELP), valuationType, incoterm, pol, pod
            items.add(m);
        }
        return items;
    }

    private static String fmt(Instant instant) {
        return instant == null ? null : YYYYMMDD.format(instant);
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}
