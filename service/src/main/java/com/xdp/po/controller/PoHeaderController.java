package com.xdp.po.controller;

import com.xdp.lib.annotation.ActionMapping;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.dto.request.PoRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.PoHeaderSearch;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.utils.ApplicationPermission;
import com.xdp.policy.utils.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Slf4j
@RestController
@RequestMapping("po-header")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Tag(name = "PoHeaderController", description = "Quản lý header đơn mua (PO): tìm kiếm, tạo, cập nhật, phê duyệt và tham chiếu dữ liệu.")
public class PoHeaderController extends BaseHeaderController<PoHeaderDTO, PoHeaderSearch> {

    final PoHeaderService poHeaderService;

    @Autowired
    com.xdp.po.integration.ContractLookupClient contractLookupClient;

    @Autowired
    com.xdp.po.integration.SalesOrderLookupClient salesOrderLookupClient;

    @Autowired
    ExecuteCrmMdService executeCrmMdService;

    @Autowired
    com.xdp.po.integration.PoSapPushService poSapPushService;

    @Autowired
    public PoHeaderController(PoHeaderService poHeaderService) {
        super(poHeaderService);
        this.poHeaderService = poHeaderService;
    }

    @GetMapping("/purchase-contracts")
    @Operation(summary = "Hợp đồng MUA đã duyệt/ký — nguồn cho ô chọn Số hợp đồng trên đơn mua")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> purchaseContracts(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestParam(required = false) String keyword
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    contractLookupClient.purchaseContracts(RequestContext.of(cid, uid), keyword));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/approved-sales-orders")
    @Operation(summary = "Đơn bán hàng (SO) đã duyệt (phân trang) — nguồn cho ô chọn Đơn bán hàng trên đơn mua")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> approvedSalesOrders(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    salesOrderLookupClient.approvedSalesOrders(RequestContext.of(cid, uid), keyword, page, size));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list-for-jobfile")
    @Operation(summary = "Danh sách đơn mua rút gọn cho ô chọn nguồn của Jobfile (luồng MUA)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> listForJobfile(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái cần lọc thêm; bỏ trống = mọi đơn còn sống")
            @RequestBody(required = false) java.util.List<Integer> statuses
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    poHeaderService.listForJobfile(RequestContext.of(cid, uid), statuses));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}/raw")
    @Operation(summary = "Đơn mua rút gọn theo id — jobfile-service gọi S2S để kiểm trạng thái")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> rawForJobfile(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @PathVariable Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    poHeaderService.rawForJobfile(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search")
    @Operation(
            summary = "Tìm kiếm đơn mua (PO)",
            description = "Trả về danh sách phân trang các đơn mua theo điều kiện tìm kiếm và bộ lọc."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> search(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm đơn mua") @RequestBody PoHeaderSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.search(RequestContext.of(cid, uid), search, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/search-for-ref")
    @Operation(
            summary = "Tìm kiếm đơn mua để tham chiếu",
            description = "Trả về danh sách đơn mua có sổ dư còn lại cho việc tơi kho, theo yêu cầu lọc nâng cao."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Tham số lọc không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchForRef(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Từ khóa tìm kiếm (mã hoặc tên)", example = "PO-2024") @RequestParam(value = "keyword", defaultValue = "#") String keyword,
            @Parameter(description = "Mã của kho hàng (Site)", example = "SITE_A") @RequestParam(value = "siteCode", defaultValue = "#") String siteCode,
            @Parameter(description = "Mã nhà cung cấp", example = "SUPPLIER_A") @RequestParam(value = "supplier", defaultValue = "#") String supplier,
            @Parameter(description = "Trạng thái đơn hàng (NEW, PARTIAL, CONFIRMED, ...)", example = "NEW") @RequestParam(value = "orderStatus", defaultValue = "#") String orderStatus,
            @Parameter(description = "Chỉ tìm đơn có số dư", example = "true") @RequestParam(value = "remainingStock", defaultValue = "false") boolean remainingStock,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.searchForRef(RequestContext.of(cid, uid), keyword, siteCode, supplier, orderStatus, remainingStock, pageable));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/search-for-ref-v2")
    @Operation(
            summary = "Tìm kiếm đơn mua để tham chiếu V2",
            description = "Trả về danh sách đơn mua còn số dư để tham chiếu, sử dụng payload tìm kiếm."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tìm kiếm thành công"),
            @ApiResponse(responseCode = "400", description = "Payload tìm kiếm không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> searchForRefV2(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện tìm kiếm đơn mua tham chiếu") @RequestBody PoHeaderSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.searchForRef(
                    RequestContext.of(cid, uid),
                    search,
                    pageable
            ));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/ref-req-gr")
    @Operation(
            summary = "Lấy danh sách PO header để tham chiếu REQ-GR",
            description = "Trả về danh sách PO header còn số lượng có thể nhập kho (đối chiếu ref_usage REQ-GR) có phân trang."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy danh sách thành công"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getPoHeadersForReqGr(
            @Parameter(description = "Mã công ty (Tenant ID)") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện lọc đơn mua tham chiếu REQ-GR") @RequestBody(required = false) PoHeaderSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getPoHeadersForReqGr(
                    RequestContext.of(cid, uid),
                    search != null ? search : new PoHeaderSearch(),
                    pageable
            ));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/{id}/transactions-req-gr")
    @Operation(
            summary = "Lấy danh sách PO transaction để tham chiếu REQ-GR",
            description = "Trả về danh sách PO transaction của PO header cùng số lượng đã sử dụng trong REQ-GR có phân trang."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy danh sách thành công"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getPoTransactionsForReqGr(
            @Parameter(description = "Mã công ty (Tenant ID)") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của PO Header") @PathVariable("id") Long headerId,
            @Parameter(description = "Điều kiện lọc dòng đơn mua tham chiếu REQ-GR") @RequestBody(required = false) PoHeaderSearch search,
            @Parameter(description = "Thông tin phân trang") Pageable pageable
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getPoTransactionsForReqGr(
                    RequestContext.of(cid, uid),
                    headerId,
                    search != null ? search : new PoHeaderSearch(),
                    pageable
            ));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/list-by")
    @Operation(
            summary = "Lấy danh sách đơn mua theo điều kiện lọc",
            description = "Trả về danh sách đơn mua (không phân trang) theo các điều kiện lọc cụ thể."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu lọc không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getListBy(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Điều kiện lọc đơn mua") @RequestBody PoHeaderSearch search
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getListBy(RequestContext.of(cid, uid), search));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping
    @Operation(
            summary = "Tạo mới đơn mua (PO)",
            description = "Tạo mới một đơn mua cùng với các dòng chi tiết."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo đơn thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> create(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu đơn mua mới") @Valid @RequestBody PoHeaderDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.create(RequestContext.of(cid, uid), dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Cập nhật đơn mua (PO)",
            description = "Cập nhật thông tin một đơn mua đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> update(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của đơn mua cần cập nhật", example = "123456") @PathVariable("id") Long id,
            @Parameter(description = "Dữ liệu đơn mua cập nhật") @Valid @RequestBody PoHeaderDTO dto
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.update(RequestContext.of(cid, uid), id, dto));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("create")
    @Operation(
            summary = "Tạo mới đơn mua (PO)",
            description = "Tạo mới một đơn mua cùng với các dòng chi tiết."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Tạo đơn thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền TẠO MỚI"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.CREATE)
    public ResponseEntity<?> createV2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Payload Request") @Valid @RequestBody PoRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.createV2(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("update/{id}")
    @Operation(
            summary = "Cập nhật đơn mua (PO)",
            description = "Cập nhật thông tin một đơn mua đã tồn tại."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cập nhật thành công"),
            @ApiResponse(responseCode = "400", description = "Dữ liệu cập nhật không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống hoặc lỗi logic nghiệp vụ")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> updateV2(
            @Parameter(description = "Id of Company") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Id of User") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Path Variable ID") @PathVariable("id") Long id,
            @Parameter(description = "Payload Request") @Valid @RequestBody PoRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.updateV2(RequestContext.of(cid, uid), id, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Lấy chi tiết đơn mua theo ID",
            description = "Trả về thông tin chi tiết của một đơn mua (header và các dòng chi tiết)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy đơn mua"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getById(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của đơn mua cần lấy", example = "123456") @PathVariable("id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getById(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/change-status/{id}/{status}")
    @Operation(
            summary = "Thay đổi trạng thái đơn mua",
            description = "Thay đổi trạng thái của một đơn mua (NEW, CONFIRMED, APPROVED, CANCELLED, ...)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Thay đổi trạng thái thành công"),
            @ApiResponse(responseCode = "400", description = "Trạng thái không hợp lệ hoặc không thể chuyển đổi"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền CẬP NHẬT"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.UPDATE)
    public ResponseEntity<?> changeStatus(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của đơn mua cần thay đổi trạng thái", example = "123456") @PathVariable("id") Long id,
            @Parameter(description = "Trạng thái mới (0=NEW, 1=CONFIRMED, 2=APPROVED, ...)", example = "1") @PathVariable("status") Integer status
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.changeStatus(RequestContext.of(cid, uid), id, status));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/get-by-ids")
    @Operation(
            summary = "Lấy danh sách đơn mua theo danh sách ID",
            description = "Trả về danh sách các đơn mua dựa trên danh sách ID được cung cấp."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "400", description = "Danh sách ID không hợp lệ hoặc rỗng"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByIds(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách ID của đơn mua") @RequestBody Set<Long> ids
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getByIds(RequestContext.of(cid, uid), ids));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/clone/{id}")
    @Operation(
            summary = "Sao chép đơn mua",
            description = "Tạo đơn mua mới bằng cách sao chép tất cả dữ liệu từ đơn một có sẵn."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Sao chép thành công"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy đơn mua gốc"),
            @ApiResponse(responseCode = "403", description = "Không có quyền"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> clone(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID của đơn mua gốc cần sao chép", example = "123456") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.clone(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/close-data/{id}")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> closeData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.closeData(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/check-data-fm/{id}")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> checkDataFM(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.checkDataFM(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /**
     * Mở đơn đã phê duyệt ra để sửa — TASK-008789.
     *
     * <p>Quyền riêng {@code adjust}, KHÔNG dùng chung {@code update}: sửa một đơn đã được duyệt là
     * việc nặng hơn sửa đơn nháp nên nghiệp vụ muốn giao cho nhóm hẹp hơn. Đổi lại phải khai quyền
     * này cho vai trò trước khi dùng được.
     *
     * <p><b>Mã quyền viết THƯỜNG.</b> Bản đầu khai {@code "ADJUST"} viết hoa nên nút Sửa đổi không
     * bao giờ hiện dù đã cấp quyền: {@code usePermission} so đúng chuỗi {@code "adjust"} trên
     * {@code Object.keys(menuActions[menuCode])}, không chuẩn hoá chữ hoa thường. Mọi mã quyền
     * khác của nền tảng đều viết thường.
     */
    @PutMapping("/start-adjust/{id}")
    @ActionMapping(action = {"adjust", Permission.ADMIN})
    ResponseEntity<?> startAdjust(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Ngôn ngữ (Locale)", example = "vi") @RequestHeader(value = "Accept-Language", defaultValue = "vi") String locale,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.startAdjust(RequestContext.of(cid, uid, locale), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/start-request/{id}")
    @ActionMapping(action = {Permission.CREATE, Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> startRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Ngôn ngữ (Locale)", example = "vi") @RequestHeader(value = "Accept-Language", defaultValue = "vi") String locale,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.startRequest(RequestContext.of(cid, uid, locale), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PutMapping("/cancel-request")
    @ActionMapping(action = {Permission.CANCEL, Permission.ADMIN})
    ResponseEntity<?> cancelRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status", required = false) Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.cancelRequest(RequestContext.of(cid, uid), status, request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/finish-request")
    @ActionMapping(action = {Permission.UPDATE, Permission.ADMIN})
    ResponseEntity<?> finishRequest(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Trạng thái") @RequestParam(value = "status") Integer status,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody WorkflowRequest request
    ) {
        try {
            poHeaderService.finishRequest(RequestContext.of(cid, uid), status, request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }


    @PostMapping("/get-by-codes")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getByCodes(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách mã") @RequestBody Set<String> codes
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getByCodes(RequestContext.of(cid, uid), codes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/open-supply/by-items")
    @Operation(
            summary = "Tìm PO đang mở theo danh sách item",
            description = "Trả về các dòng PO đã duyệt, chưa đóng và còn số lượng chưa nhận hàng, theo danh sách mã hàng - dùng cho các service khác (vd MRP) gộp nguồn cung PO theo item mà không cần biết trước mã PO."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lấy dữ liệu thành công"),
            @ApiResponse(responseCode = "403", description = "Không có quyền - yêu cầu quyền XEM"),
            @ApiResponse(responseCode = "500", description = "Lỗi xử lý hệ thống")
    })
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getOpenSupplyByItems(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Danh sách mã hàng") @RequestBody Set<String> itemCodes
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.getOpenSupplyByItemCodes(RequestContext.of(cid, uid), itemCodes));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/import-data")
    @ActionMapping(action = Permission.CREATE)
    public ResponseEntity<?> importData(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Dữ liệu yêu cầu") @RequestBody ImportRequest<PoHeaderDTO> request
    ) {
        try {
            return ResponseUtils.handlerSuccess(poHeaderService.importData(RequestContext.of(cid, uid), request));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    // =========================================================
    // FR-004: Pass-through endpoints → MDM (Incoterm + Delivery Point)
    // FE gọi qua scm-po thay vì gọi thẳng MDM để giữ auth thống nhất
    // =========================================================

    @GetMapping("/incoterm/versions")
    @Operation(summary = "Danh sách phiên bản Incoterm từ MDM (FR-004 dropdown)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getIncotermVersions(
            @Parameter(description = "Mã công ty") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng") @RequestHeader(name = "uid", defaultValue = "system") String uid
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    executeCrmMdService.getIncotermVersions(RequestContext.of(cid, uid)));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/incoterm/terms")
    @Operation(summary = "Danh sách Incoterm term theo phiên bản (cascade — FR-004)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getIncotermTerms(
            @Parameter(description = "Mã công ty") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "ID phiên bản Incoterm đã chọn") @RequestParam Long versionId
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    executeCrmMdService.getIncotermTermsByVersion(RequestContext.of(cid, uid), versionId));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/delivery-points")
    @Operation(summary = "Danh sách điểm giao nhận từ MDM (Điểm xuất / Điểm đến — FR-004)")
    @ActionMapping(action = ApplicationPermission.VIEW)
    public ResponseEntity<?> getDeliveryPoints(
            @Parameter(description = "Mã công ty") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Từ khóa tìm kiếm") @RequestParam(required = false) String keyword,
            @Parameter(description = "Trang (0-based)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Kích thước trang") @RequestParam(defaultValue = "20") int size
    ) {
        try {
            return ResponseUtils.handlerSuccess(
                    executeCrmMdService.getDeliveryPoints(RequestContext.of(cid, uid), keyword, page, size));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @GetMapping("/test-notify/{id}")
    @ActionMapping(action = Permission.VIEW)
    ResponseEntity<?> testNotify(
            @Parameter(description = "Mã công ty (Tenant ID)", example = "137") @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @Parameter(description = "Mã người dùng", example = "123e4567-e89b-12d3-a456-426614174000") @RequestHeader(name = "uid", defaultValue = "system") String uid,
            @Parameter(description = "Mã ID (Khóa chính)") @PathVariable(value = "id") Long id
    ) {
        try {
            poHeaderService.testNotify(RequestContext.of(cid, uid), id);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    /**
     * Bản đầy đủ của đơn cho bên tích hợp SAP đọc — cùng khuôn với
     * {@code GET /so-header/sap-push-dto/{id}} của Đơn bán hàng.
     *
     * <p>Gọi từ service sang service: sap-integration-service nhận tin báo trên Kafka rồi gọi ngược
     * vào đây lấy dữ liệu, thay vì nhét cả payload vào sự kiện. Nhờ vậy chỉ còn MỘT hợp đồng dữ
     * liệu, không phải hai bản khớp nhau bằng tay như trước.
     */
    @GetMapping("/sap-push-dto/{id}")
    @ActionMapping(action = Permission.VIEW, role = "internal")
    @Operation(summary = "Bản đầy đủ của đơn mua hàng cho bên tích hợp SAP đọc")
    ResponseEntity<?> sapPushDto(
            @RequestHeader(name = "cid", defaultValue = "0") Long cid,
            @RequestHeader(name = "uid", defaultValue = "sap-sync") String uid,
            @PathVariable(value = "id") Long id
    ) {
        try {
            return ResponseUtils.handlerSuccess(poSapPushService.buildPushData(RequestContext.of(cid, uid), id));
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

    @PostMapping("/validate")
    @Operation(summary = "Kiem tra PO")
    @ActionMapping(action = {Permission.ADMIN, Permission.CREATE, Permission.UPDATE})
    ResponseEntity<?> validate(@RequestHeader(name = "cid", defaultValue = "0") Long cid,
                                    @RequestHeader(name = "uid", defaultValue = "system") String uid,
                                    @RequestBody PoRequest request) {
        try {
            poHeaderService.validateFromEbidding(RequestContext.of(cid, uid), request);
            return ResponseUtils.handlerSuccess();
        } catch (Exception e) {
            return ResponseUtils.handlerException(e);
        }
    }

}
