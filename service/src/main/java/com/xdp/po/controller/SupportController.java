package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.request.SupportProcessRequest;
import com.xdp.po.dto.request.SupportPurchaseTypeRequest;
import com.xdp.po.dto.request.SupportToleranceRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.PrHeaderService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("support")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "SupportController", description = "API hỗ trợ tra cứu dữ liệu phụ trợ và danh mục liên quan đến hệ thống.")
public class SupportController {

    final SupportService supportService;
    final PrHeaderService prHeaderService;
    final PoHeaderService poHeaderService;
    final GrHeaderService grHeaderService;

    @PutMapping("/adjust-pr-purchase-type")
    @Operation(
            summary = "Hỗ trợ điều chỉnh loại mua hàng của PR",
            description = "Cập nhật purchaseType của một PR thành centralized hoặc decentralized; không thay đổi trạng thái và workflow của chứng từ."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Điều chỉnh loại mua hàng thành công"),
            @ApiResponse(responseCode = "400", description = "Payload, key, loại chứng từ hoặc loại mua hàng không hợp lệ"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy PR trong công ty hiện tại"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    ResponseEntity<?> adjustPrPurchaseType(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thông tin loại mua hàng cần điều chỉnh") @Valid @RequestBody SupportPurchaseTypeRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            ApplicationConstants.WorkflowRootType type = supportService.validateSupportRequest(
                    request.getType(), request.getId(), request.getKey()
            );
            if (type != ApplicationConstants.WorkflowRootType.PR) {
                throw new BusinessException(ApplicationConstants.ValidationCode.support_purchase_type_adjustment_only_pr);
            }
            return ResponseUtils.handlerSuccess(prHeaderService.adjustPurchaseType(
                    context, request.getId(), request.getPurchaseType()
            ));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/adjust-tolerance")
    @Operation(
            summary = "Hỗ trợ điều chỉnh dung sai nhận hàng của PO",
            description = "Chỉ xử lý PO trạng thái APPROVED (1), PENDING (2) hoặc NEW (5), đồng thời cập nhật toleranceType/toleranceRate trên header và toleranceConfig trên toàn bộ transaction."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Điều chỉnh dung sai thành công"),
            @ApiResponse(responseCode = "400", description = "Payload, key, trạng thái hoặc loại dung sai không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    ResponseEntity<?> adjustTolerance(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thông tin dung sai cần điều chỉnh") @Valid @RequestBody SupportToleranceRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            ApplicationConstants.WorkflowRootType type = supportService.validateSupportRequest(
                    request.getType(), request.getId(), request.getKey()
            );
            if (type != ApplicationConstants.WorkflowRootType.PO) {
                throw new BusinessException(ApplicationConstants.ValidationCode.support_tolerance_adjustment_only_po);
            }
            return ResponseUtils.handlerSuccess(poHeaderService.adjustReceivingTolerance(
                    context,
                    request.getId(),
                    request.getToleranceType(),
                    request.getToleranceRate()
            ));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-approved")
    @Operation(
            summary = "Hỗ trợ hủy chứng từ đã ghi nhận",
            description = "Chỉ xử lý chứng từ APPROVED (1) hoặc PENDING (2); luôn rollback FM/ngân sách/RefUsage. Truyền cancelWorkflow=false để giữ nguyên workflow và hủy riêng sau bằng /support/cancel-workflow."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Hủy chứng từ thành công"),
            @ApiResponse(responseCode = "400", description = "Payload, type, key hoặc ràng buộc tham chiếu không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    ResponseEntity<?> cancelApproved(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thông tin chứng từ cần hủy") @Valid @RequestBody SupportProcessRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            ApplicationConstants.WorkflowRootType type = supportService.validateSupportRequest(request);
            WorkflowRequest workflowRequest = WorkflowRequest.builder()
                    .rootId(request.getId())
                    .requestedBy(uid)
                    .build();
            Object response = switch (type) {
                case PR -> prHeaderService.cancelSupportRequest(
                        context, workflowRequest, !Boolean.FALSE.equals(request.getCancelWorkflow())
                );
                case PO -> poHeaderService.cancelSupportRequest(
                        context, workflowRequest, !Boolean.FALSE.equals(request.getCancelWorkflow())
                );
                case GR -> grHeaderService.cancelSupportRequest(
                        context, workflowRequest, !Boolean.FALSE.equals(request.getCancelWorkflow())
                );
                default -> throw new BusinessException(ApplicationConstants.ValidationCode.support_not_support_type, type);
            };
            log.info(
                    "---> SupportController.cancelApproved() ---> Completed [companyId={}, requester={}, type={}, id={}, cancelWorkflow={}]",
                    cid, uid, type, request.getId(), !Boolean.FALSE.equals(request.getCancelWorkflow())
            );
            return ResponseUtils.handlerSuccess(response);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/send-request")
    @Operation(
            summary = "Hỗ trợ gửi duyệt không khởi tạo workflow",
            description = "Chạy đầy đủ validate, RefUsage, FM và cập nhật trạng thái PENDING nhưng bỏ qua bước khởi tạo workflow."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Gửi duyệt thành công"),
            @ApiResponse(responseCode = "400", description = "Payload, type hoặc key không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    ResponseEntity<?> sendRequestWithoutWorkflow(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thông tin chứng từ cần gửi duyệt") @Valid @RequestBody SupportProcessRequest request
    ) {
        try {
            RequestContext context = RequestContext.of(cid, uid);
            ApplicationConstants.WorkflowRootType type = supportService.validateSupportRequest(request);
            Object response = switch (type) {
                case PR -> prHeaderService.sendRequestWithoutWorkflow(context, request.getId());
                case PO -> poHeaderService.sendRequestWithoutWorkflow(context, request.getId());
                case GR -> grHeaderService.sendRequestWithoutWorkflow(context, request.getId());
                default -> throw new BusinessException(ApplicationConstants.ValidationCode.support_not_support_type, type);
            };
            log.info(
                    "---> SupportController.sendRequestWithoutWorkflow() ---> Completed [companyId={}, requester={}, type={}, id={}]",
                    cid, uid, type, request.getId()
            );
            return ResponseUtils.handlerSuccess(response);
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-workflow")
    @Operation(
            summary = "Hỗ trợ hủy workflow của chứng từ",
            description = "Hủy trực tiếp workflow theo loại chứng từ PR, PO hoặc GR; không thay đổi trạng thái chứng từ."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Hủy workflow thành công"),
            @ApiResponse(responseCode = "400", description = "Payload, type hoặc key không hợp lệ"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    ResponseEntity<?> cancelWorkflow(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Thông tin chứng từ cần hủy workflow") @Valid @RequestBody SupportProcessRequest request
    ) {
        try {
            supportService.cancelWorkflow(RequestContext.of(cid, uid), request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/get-item-group-with-ci")
    @Operation(
            summary = "Lấy nhóm hàng hóa với chi tiết",
            description = "Trả về danh sách nhóm hàng hóa kèm theo thông tin chi tiết của công ty."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = {Permission.ADMIN, Permission.VIEW})
    ResponseEntity<?> getItemGroupWithCI(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(supportService.getItemGroupWithCI(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
