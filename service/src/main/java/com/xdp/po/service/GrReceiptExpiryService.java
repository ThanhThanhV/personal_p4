package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InvTransactionDTO;
import com.xdp.scm_inv.sdk.utils.ReceiptExpiryRules;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Điều phối NSX/HSD của GR mua hàng bằng quy tắc chung với Inventory.
 * Item được nạp theo batch; caller quản lý transaction và lưu ngày/snapshot cùng phiếu.
 */
@Service
@RequiredArgsConstructor
public class GrReceiptExpiryService {

    private static final int ITEM_BATCH_SIZE = 200;

    private final MdPoCatalog mdCatalog;

    private final GrStockLimitService stockLimits;

    public void record(RequestContext context, Long headerId, String headerCode,
                       StockLimitResult result, String action) {
        stockLimits.record(context, headerId, headerCode, action, result);
    }

    public void record(RequestContext context, GrHeader header, String action) {
        stockLimits.record(context, header.getId(), header.getCode(), action, header.getStockLimit());
    }

    public void record(RequestContext context, GrHeaderDTO header, String action) {
        stockLimits.record(context, header.getId(), header.getCode(), action, header.getStockLimit());
    }

    public static boolean applies(GrHeaderDTO header) {
        // Chỉ GR mua hàng áp dụng công thức receipt; phiếu nhập trả hàng giữ luồng riêng.
        return ApplicationConstants.BusinessType.GR_PO.getValue().equals(header.getTransType())
                || ApplicationConstants.BusinessType.GR.getValue().equals(header.getTransType());
    }

    public static void capture(GrHeaderDTO header, GrTransactionDTO line, GrTransactionDTO stored,
                               ItemDTO item, Instant now, boolean freeze) {
        if (!applies(header)) {
            return;
        }
        // Ngày chứng từ PO sẽ thành transDate khi sync sang Kho, nên tính và kiểm tra cùng mốc này.
        InvTransactionDTO receipt = receipt(line);
        receipt.setItemId(item.getId());
        receipt.setItemCode(item.getCode());
        // Manual được thiếu ngày để kho nhận nháp; ngày đã nhập sai vẫn bị chặn.
        ReceiptExpiryRules.capture(receipt, stored == null ? null : receipt(stored), item,
                header.getDocumentDate(), !Boolean.TRUE.equals(header.getSyncAuto()));
        ReceiptExpiryRules.validateDates(receipt, header.getDocumentDate(), now);
        // Gửi duyệt chốt snapshot trước FM/RefUsage/workflow; sync lại giữ cấu hình đã chốt.
        if (freeze) {
            ReceiptExpiryRules.freeze(receipt);
            if (Boolean.TRUE.equals(header.getSyncAuto())) {
                ReceiptExpiryRules.validateStored(receipt, header.getDocumentDate());
            }
        }
        // GR nhận cùng timestamp NSX/HSD với kho; MANUAL giữ nguyên mốc expiredAt sau kiểm tra.
        line.setItemId(item.getId());
        line.setManufacturedAt(receipt.getManufacturedAt());
        line.setExpiredAt(receipt.getExpiredAt());
        line.setData(receipt.getData());
    }

    public void validateLine(RequestContext context, GrHeaderDTO header, GrTransactionDTO line,
                             GrTransactionDTO stored) {
        if (!applies(header)) {
            return;
        }
        validateLine(context, header, line, stored, loadItems(context, List.of(line)).get(line.getItemId()));
    }

    public void validateLine(RequestContext context, GrHeaderDTO header, GrTransactionDTO line,
                             GrTransactionDTO stored, ItemDTO item) {
        if (!applies(header)) return;
        if (item == null || !Objects.equals(item.getStatus(), ApplicationConstants.ENTITY_ACTIVE)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_transaction_not_found_item);
        }
        stockLimits.checkLine(context, header, line, stored, item);
        // Update phải so bản DB trước khi sửa entity để phân biệt ngày cũ và HSD sửa tay.
        capture(header, line, stored, item, context.getRequestTime(), false);
    }

    public void validateLines(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines,
                              boolean freeze) {
        validateLines(context, header, lines, freeze, Map.of(), null);
    }

    public void validateLines(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines,
                              boolean freeze, Map<String, ItemDTO> knownItems, GrStockLimitService.Check prepared) {
        validateLines(context, header, lines, freeze, knownItems, prepared, true);
    }

    private void validateLines(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines,
                               boolean freeze, Map<String, ItemDTO> knownItems,
                               GrStockLimitService.Check prepared, boolean checkStock) {
        if (!applies(header) || lines.isEmpty()) return;
        Map<Long, ItemDTO> byId = knownItems.values().stream()
                .collect(Collectors.toMap(ItemDTO::getId, item -> item, (first, next) -> first));
        List<GrTransactionDTO> missing = lines.stream().filter(line -> !byId.containsKey(line.getItemId())).toList();
        if (!missing.isEmpty()) byId.putAll(loadItems(context, missing));
        GrStockLimitService.Check stock = !checkStock ? null : prepared != null ? prepared
                : stockLimits.prepare(context, header, lines, byId);
        stockLimits.completeExchanges(context, stock, byId.values());
        for (GrTransactionDTO line : lines) {
            ItemDTO item = byId.get(line.getItemId());
            if (item == null || !Objects.equals(item.getStatus(), ApplicationConstants.ENTITY_ACTIVE)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_transaction_not_found_item);
            }
            if (stock != null) stock.maximum(line, item);
            capture(header, line, line, item, context.getRequestTime(), freeze);
        }
    }

    public void validateEntities(RequestContext context, GrHeader header, List<GrTransaction> entities,
                                 boolean freeze) {
        GrHeaderDTO headerDTO = MapperUtils.copy(header, new GrHeaderDTO());
        if (!applies(headerDTO)) {
            return;
        }
        // Kiểm tra toàn bộ bản sao trước, tránh sửa dở các managed entity nếu có dòng lỗi.
        List<GrTransactionDTO> lines = entities.stream()
                .map(entity -> MapperUtils.copy(entity, new GrTransactionDTO())).toList();
        validateLines(context, headerDTO, lines, freeze);
        header.setStockLimit(headerDTO.getStockLimit());
        Map<Long, GrTransactionDTO> byId = new HashMap<>();
        lines.forEach(line -> byId.put(line.getId(), line));
        // Caller commit ngày/data cùng header trong transaction hiện hữu, không save/flush riêng.
        for (GrTransaction entity : entities) {
            GrTransactionDTO line = byId.get(entity.getId());
            entity.setManufacturedAt(line.getManufacturedAt());
            entity.setExpiredAt(line.getExpiredAt());
            entity.setData(line.getData());
        }
    }

    public void validateForSync(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines) {
        if (!applies(header)) {
            return;
        }
        // Chỉ thiếu hẳn khóa mới chụp Item hiện hành; khóa có giá trị null/hỏng vẫn phải báo lỗi.
        List<GrTransactionDTO> missing = lines.stream()
                .filter(line -> line.getData() == null || !line.getData().containsKey(ReceiptExpiryRules.KEY)).toList();
        validateLines(context, header, missing, true, Map.of(), null, false);
        // Sync dùng snapshot frozen; manual chỉ nới thiếu ngày, không bỏ kiểm tra ngày đã nhập.
        for (GrTransactionDTO line : lines) {
            InvTransactionDTO receipt = receipt(line);
            ReceiptExpiryRules.validateStored(receipt, header.getDocumentDate(),
                    !Boolean.TRUE.equals(header.getSyncAuto()));
            ReceiptExpiryRules.validateDates(receipt, header.getDocumentDate(), context.getRequestTime());
        }
    }

    private Map<Long, ItemDTO> loadItems(RequestContext context, List<GrTransactionDTO> lines) {
        List<Long> ids = lines.stream().map(GrTransactionDTO::getItemId).filter(Objects::nonNull)
                .distinct().sorted().toList();
        Map<Long, ItemDTO> result = new HashMap<>();
        for (int from = 0; from < ids.size(); from += ITEM_BATCH_SIZE) {
            Set<Long> batch = Set.copyOf(ids.subList(from, Math.min(from + ITEM_BATCH_SIZE, ids.size())));
            Map<Long, ItemDTO> chunk = mdCatalog.itemsByIds(context, batch);
            if (chunk != null) {
                result.putAll(chunk);
            }
        }
        return result;
    }

    private static InvTransactionDTO receipt(GrTransactionDTO line) {
        // Copy Map để bộ quy tắc chung không sửa trực tiếp metadata của DTO nguồn.
        return InvTransactionDTO.builder()
                .itemId(line.getItemId()).itemCode(line.getItemCode()).itemName(line.getItemName())
                .manufacturedAt(line.getManufacturedAt()).expiredAt(line.getExpiredAt())
                .refreshExpiryPolicy(line.getRefreshExpiryPolicy())
                .data(line.getData() == null ? null : new HashMap<>(line.getData())).build();
    }
}
