package com.xdp.po.report.purchase_transaction;

import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionMovement;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRow;
import com.xdp.po.utils.ApplicationConstants.Report;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.OpenAPI;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Map;

/**
 * Đồng bộ danh sách loại giao dịch trong Swagger với cấu hình nghiệp vụ tại ApplicationConstants.
 * Không lặp danh sách allowableValues trên request, dòng UI và DTO nguồn để tránh tài liệu lệch code.
 */
@Component
public class PurchaseTransactionReportOpenApiCustomizer implements GlobalOpenApiCustomizer {

    @Override
    public void customise(OpenAPI openApi) {
        if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
            return;
        }

        Map<String, Schema> schemas = openApi.getComponents().getSchemas();
        applyTransactions(schemas.get(PurchaseTransactionReportRequest.class.getSimpleName()), "transactions", true);
        applyTransactions(schemas.get(PurchaseTransactionReportRow.class.getSimpleName()), "transaction", false);
        applyTransactions(schemas.get(PurchaseTransactionMovement.class.getSimpleName()), "transaction", false);
    }

    // Swagger models dùng Schema raw cho properties; enum thực tế luôn là danh sách String.
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void applyTransactions(Schema model, String fieldName, boolean array) {
        if (model == null || model.getProperties() == null) {
            return;
        }

        Schema property = (Schema) model.getProperties().get(fieldName);
        Schema target = property == null || !array ? property : property.getItems();
        if (target != null) {
            target.setEnum(new ArrayList<>(Report.PURCHASE_TRANSACTION_TYPES));
        }
    }
}
