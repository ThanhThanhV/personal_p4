package com.xdp.po.report.purchase_transaction;

import com.xdp.po.report.purchase_transaction.controller.PurchaseTransactionReportController;
import com.xdp.po.report.purchase_transaction.dto.*;
import com.xdp.po.utils.ApplicationConstants.Report;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.LinkedHashMap;
import static org.assertj.core.api.Assertions.*;

class PurchaseReportSwaggerTest {
    @Test
    void swaggerResolvesEnvelopeNestedGroupsRowsAndRequiredDateFilters() {
        Map<String, Schema> models = new LinkedHashMap<>(
                ModelConverters.getInstance().readAll(PurchaseReportApiResponse.Search.class));
        assertThat(models).containsKeys("PurchaseTransactionSearchEnvelope", "PurchaseTransactionReportResponse",
                "PurchaseTransactionReportGroup", "PurchaseTransactionReportRow");
        assertThat(models.get("PurchaseTransactionReportRow").getRequired()).contains("poCode");
        assertThat(models.get("PurchaseTransactionReportRow").getProperties()).containsKeys(
                "rowNumber", "documentDate", "referenceDocument", "poCode", "itemCode", "itemName", "lotCode",
                "serialNumbers", "unit", "transactionType", "quantity", "unitPrice", "amount", "currency",
                "glDocumentCode", "movementDirection", "warehouseCode", "warehouseName", "relatedWarehouseCode", "relatedWarehouseName");
        Schema groups = (Schema) models.get("PurchaseTransactionReportResponse").getProperties().get("groups");
        assertThat(groups.getItems().get$ref()).isEqualTo("#/components/schemas/PurchaseTransactionReportGroup");
        Schema rows = (Schema) models.get("PurchaseTransactionReportGroup").getProperties().get("rows");
        assertThat(rows.getItems().get$ref()).isEqualTo("#/components/schemas/PurchaseTransactionReportRow");
        Map<String, Schema> filters = ModelConverters.getInstance().readAll(PurchaseTransactionReportRequest.class);
        assertThat(filters.get("PurchaseTransactionReportRequest").getRequired()).contains("fromDate", "toDate");
        models.putAll(filters);
        OpenAPI api = new OpenAPI().components(new Components().schemas(models));
        new PurchaseTransactionReportOpenApiCustomizer().customise(api);
        Schema types = (Schema) filters.get("PurchaseTransactionReportRequest").getProperties().get("transactions");
        assertThat(types.getItems().getEnum()).containsExactlyElementsOf(Report.PURCHASE_TRANSACTION_TYPES);
        Schema rowType = (Schema) models.get("PurchaseTransactionReportRow").getProperties().get("transaction");
        assertThat(rowType.getEnum()).containsExactlyElementsOf(Report.PURCHASE_TRANSACTION_TYPES);
    }

    @Test
    void eachEndpointDeclaresSuccessAndErrorResponses() {
        for (Method method : PurchaseTransactionReportController.class.getDeclaredMethods()) {
            ApiResponses responses = method.getAnnotation(ApiResponses.class);
            assertThat(responses).isNotNull();
            assertThat(responses.value()).extracting(response -> response.responseCode()).contains("200", "400", "403", "500");
        }
    }

    @Test
    void poCodeOptionsDocumentAStringPageAndTheReportAcceptsAnArrayOfPoCodes() {
        Map<String, Schema> models = ModelConverters.getInstance().readAll(PurchaseReportApiResponse.PoCodes.class);
        Schema envelope = models.get("PurchaseTransactionPoCodesEnvelope");
        assertThat(envelope).isNotNull();
        Schema pageRef = (Schema) envelope.getProperties().get("data");
        Schema page = models.get(pageRef.get$ref().substring("#/components/schemas/".length()));
        assertThat(page.getProperties()).containsKeys("content", "page", "pageSize", "total");
        Schema content = (Schema) page.getProperties().get("content");
        assertThat(content.getItems().getType()).isEqualTo("string");

        Schema request = ModelConverters.getInstance().readAll(PurchaseTransactionReportRequest.class)
                .get("PurchaseTransactionReportRequest");
        Schema poCodes = (Schema) request.getProperties().get("poCodes");
        assertThat(poCodes.getItems().getType()).isEqualTo("string");
    }

    @Test
    void reportAcceptsItemAndVendorIdsAndCodesProvidedByTheFrontend() {
        Schema request = ModelConverters.getInstance().readAll(PurchaseTransactionReportRequest.class)
                .get("PurchaseTransactionReportRequest");
        assertThat(((Schema) request.getProperties().get("itemCodes")).getItems().getType()).isEqualTo("string");
        assertThat(((Schema) request.getProperties().get("vendorCodes")).getItems().getType()).isEqualTo("string");
        assertThat(((Schema) request.getProperties().get("itemIds")).getItems().getType()).isEqualTo("integer");
        assertThat(((Schema) request.getProperties().get("vendorIds")).getItems().getType()).isEqualTo("integer");
    }

    @Test
    void reportOnlyExposesSearchExportAndPoCodeOptions() {
        Map<String, String> endpoints = new LinkedHashMap<>();
        for (Method method : PurchaseTransactionReportController.class.getDeclaredMethods()) {
            org.springframework.web.bind.annotation.GetMapping get = method.getAnnotation(
                    org.springframework.web.bind.annotation.GetMapping.class);
            org.springframework.web.bind.annotation.PostMapping post = method.getAnnotation(
                    org.springframework.web.bind.annotation.PostMapping.class);
            if (get != null) {
                endpoints.put(method.getName(), "GET " + get.value()[0]);
            } else if (post != null) {
                endpoints.put(method.getName(), "POST " + (post.value().length == 0 ? "" : post.value()[0]));
            }
        }

        assertThat(endpoints).containsOnly(
                entry("search", "POST "), entry("export", "POST /export"), entry("poCodes", "GET /po-codes")
        );
    }
}
