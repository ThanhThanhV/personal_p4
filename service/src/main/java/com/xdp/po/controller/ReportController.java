package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.search.HistoryOrderReportSearch;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.service.report.ExecutePurchaseReportService;
import com.xdp.po.service.report.HistoryPurchaseOrderService;
import com.xdp.po.service.report.InventoryReceiptReportService;
import com.xdp.po.service.report.PurchaseRequisitionReportService;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("report")
@RequiredArgsConstructor
@Tag(name = "ReportController", description = "Các endpoint báo cáo SCM: báo cáo đề xuất mua, lịch sử đơn hàng, nhập kho và thực hiện đơn mua.")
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

    // Báo cáo yêu cầu mua hàng (phân trang)
    @PostMapping("/purchase-requisition-report/page")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> PurchaseRequisitionReportPage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(prReportService.getPRDetails(RequestContext.of(cid, uid), request, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    // Báo cáo lịch sử đơn hàng
    @PostMapping("/history-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> HistoryOrderReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(historyPurchaseOrderService.getHistoryOrder(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo lịch sử đơn hàng (phân trang)
    @PostMapping("/history-order-report/page")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> HistoryOrderReportPage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(historyPurchaseOrderService.getHistoryOrder(RequestContext.of(cid, uid), request, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo nhập hàng về kho
    @PostMapping("/inbound-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> InboundOrderReport(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(inventoryReceiptReportService.report(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo nhập hàng về kho (phân trang)
    @PostMapping("/inbound-order-report/page")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> InboundOrderReportPage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(inventoryReceiptReportService.report(RequestContext.of(cid, uid), request, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    // Báo cáo thực hiện đơn mua hàng
    @PostMapping("/purchase-order-report")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> PurchaseOrderReport(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request
    ) {
        try {
            return ResponseUtils.handlerSuccess(executePurchaseReportService.getReport(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // Báo cáo thực hiện đơn mua hàng (phân trang)
    @PostMapping("/purchase-order-report/page")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> PurchaseOrderReportPage(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @RequestBody ReportSearch request,
            @Parameter(description = "Pageable") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(executePurchaseReportService.getReport(RequestContext.of(cid, uid), request, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }
}
