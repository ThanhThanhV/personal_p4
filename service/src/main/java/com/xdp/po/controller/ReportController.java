package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.service.report.ExecutePurchaseReportService;
import com.xdp.po.service.report.HistoryPurchaseOrderService;
import com.xdp.po.service.report.InventoryReceiptReportService;
import com.xdp.po.service.report.PurchaseRequisitionReportService;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("report")
@RequiredArgsConstructor
public class ReportController {
    final PurchaseRequisitionReportService prReportService;
    final HistoryPurchaseOrderService historyPurchaseOrderService;
    final InventoryReceiptReportService inventoryReceiptReportService;
    final ExecutePurchaseReportService executePurchaseReportService;

    // Báo cáo yêu cầu mua hàng
    @PostMapping("/purchase-requisition-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> PurchaseRequisitionReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(prReportService.getPRDetails(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo lịch sử đơn hàng
    @PostMapping("/history-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> HistoryOrderReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
//            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(historyPurchaseOrderService.getHistoryOrder(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo nhập hàng về kho
    @PostMapping("/inbound-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> InboundOrderReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(inventoryReceiptReportService.report(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo thực hiện đơn mua hàng
    @PostMapping("/purchase-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> PurchaseOrderReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid
//            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(executePurchaseReportService.getReport(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
