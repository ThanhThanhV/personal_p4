package com.xdp.po.integration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.PoHeader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Báo tin cho bên tích hợp SAP khi đơn mua hàng được duyệt hoặc đổi.
 *
 * <p><b>Chỉ báo tin, KHÔNG gửi kèm dữ liệu.</b> Connector ({@code sap-integration-service}) nhận
 * được thì gọi ngược {@code GET /po-header/sap-push-dto/{id}} để lấy bản đầy đủ, rồi tự ánh xạ sang
 * {@code CREATE_PURCHASE_ORDER}. Giống hệt cách Đơn bán hàng / Khách hàng / Nhà cung cấp đang làm.
 *
 * <p><b>Vì sao bỏ cách cũ.</b> Bản trước dựng sẵn payload đầy đủ ngay tại đây rồi nhét vào Kafka,
 * nên tồn tại hai hợp đồng dữ liệu phải khớp nhau bằng tay — và chúng đã lệch thật: bên này đặt khoá
 * {@code siteCode}/{@code warehouseCode}, {@code PoSyncEvent} bên kia đọc {@code siteId}/{@code
 * warehouseId}. Vì {@code PoSyncEvent} khai {@code @JsonIgnoreProperties(ignoreUnknown = true)} nên
 * khoá lệch bị nuốt im lặng và {@code PLANT} tới SAP là rỗng — trong khi plant là trường bắt buộc.
 * Không có cảnh báo nào, chỉ có đơn bị SAP từ chối.
 *
 * <p>Cách cũ còn bỏ sót toàn bộ trường riêng của Stavian ({@code incotermVersionId}, POL, POD,
 * người mua, hình thức thanh toán): chúng nằm ở bảng {@code sta_po_header_ext}, chỉ lấy được qua
 * {@code loadExtraFields()}, mà hàm dựng payload lại nhận entity lõi nên không nhìn thấy.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SapPoProcess {

    @Value("${nspace.publish-handler.topic-sync.sap.po:scm-po-service-sap-po-sync}")
    String sapPoTopic;

    private final EventPublish eventPublish;

    /** PO vừa duyệt → SAP CREATE_PURCHASE_ORDER. */
    public void syncOnApproval(RequestContext context, PoHeader header) {
        publish(context, header, "CREATE", null);
    }

    /** PO đã duyệt có thay đổi → SAP UPDATE_PURCHASE_ORDER ({@code poNumber} là EBELN đang giữ trên CRM). */
    public void syncOnUpdate(RequestContext context, PoHeader header, String poNumber) {
        publish(context, header, "UPDATE", poNumber);
    }

    private void publish(RequestContext context, PoHeader header, String action, String poNumber) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("action", action);
            payload.put("poId", header.getId());
            payload.put("poCode", header.getCode());   // khoá đối chiếu lúc ghi ngược EBELN
            payload.put("poNumber", poNumber);

            eventPublish.publish(
                    sapPoTopic, context.getCompanyId(),
                    EventRequest.builder()
                            .companyId(context.getCompanyId())
                            .event(PoHeader.class.getSimpleName())
                            .payload(payload)
                            .build());
            log.info("---> SAP PO sync published ---> action: {}, po: {}, id: {}",
                    action, header.getCode(), header.getId());
        } catch (Exception e) {
            // Nuốt lỗi có chủ đích: hỏng đường báo tin thì không được kéo đổ giao dịch duyệt đơn.
            log.error("---> SAP PO sync error ---> action: {}, po: {}", action, header.getCode(), e);
        }
    }
}
