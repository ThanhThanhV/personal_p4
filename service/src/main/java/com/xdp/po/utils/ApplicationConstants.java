package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BusinessState;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.MessageContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.ADJ_IN;
import static com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.ADJ_OUT;
import static com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.GR;
import static com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.TRANSFER;

public class ApplicationConstants extends Constants {

    /** Cấu hình dùng chung và phạm vi nghiệp vụ của các báo cáo PO. */
    public static final class Report {

        public static final int MAX_PAGE_SIZE = 100;
        public static final String ALL_CODES = "#";

        // Mã giao dịch thuộc Kho: tái sử dụng SDK, không tạo một bộ mã GR/ADJ/TRANSFER riêng tại PO.
        public static final List<String> PURCHASE_TRANSACTION_TYPES = List.of(
                GR.getValue(),
                ADJ_IN.getValue(),
                ADJ_OUT.getValue(),
                TRANSFER.getValue()
        );

        public static final Map<String, String> PURCHASE_TRANSACTION_MESSAGES = Map.of(
                GR.getValue(), "report.purchase_transaction.type.receipt",
                ADJ_IN.getValue(), "report.purchase_transaction.type.increase",
                ADJ_OUT.getValue(), "report.purchase_transaction.type.decrease"
        );

        public static final String TRANSFER_OUT_MESSAGE = "report.purchase_transaction.type.transfer_out";
        public static final String TRANSFER_IN_MESSAGE = "report.purchase_transaction.type.transfer_in";

        private Report() {
        }
    }

    // Status Workflow
    public static final Integer STATUS_APPROVED = 1;
    public static final Integer STATUS_PENDING = 2;
    public static final Integer STATUS_REJECTED = 3;
    public static final Integer STATUS_CANCELLED = 4;
    public static final Integer STATUS_NEW = 5;
    public static final Integer STATUS_RE_OPEN = 6;
    public static final Integer STATUS_EXPIRED = 7;
    public static final Integer STATUS_REQUEST = 8;
    /**
     * Đang sửa đổi (TASK-008789) — đơn đã duyệt được mở ra sửa, chờ gửi duyệt lại.
     *
     * <p>PO lấy 9 còn Đơn bán hàng lấy 6: hai bên vốn đã lệch dải số từ trước (PO dùng tới 8),
     * ép cho trùng thì phải đụng vào dải đang chạy.
     */
    public static final Integer STATUS_ADJUSTING = 9;
    // Entity Status
    public static final Integer ENTITY_ACTIVE = 1;
    public static final Integer ENTITY_INACTIVE = 0;

    public enum STATE {
        INIT, PENDING, CANCELED, REJECTED, APPROVED, ERROR
    }

    public static final BigDecimal EPSILON = new BigDecimal("0.0001");

    @Getter
    @AllArgsConstructor
    public enum CommonStatus {
        APPROVED(1, ValidationCode.field_status_approved),
        PENDING(2, ValidationCode.field_status_pending),
        REJECTED(3, ValidationCode.field_status_rejected),
        CANCELLED(4, ValidationCode.field_status_canceled),
        NEW(5, ValidationCode.field_status_new);

        private final int code;
        private final ApplicationConstants.ValidationCode text;

        private static final Map<Integer, CommonStatus> MAP =
                Arrays.stream(values())
                        .collect(Collectors.toMap(CommonStatus::getCode, e -> e));

        public static String toText(Integer code) {
            if (code == null) return StringUtils.EMPTY;
            CommonStatus st = MAP.get(code);
            return st != null ? MessageContext.getMessage(st.getText().msg) : StringUtils.EMPTY;
        }
    }

    @Getter
    public enum Application {
        SCM_PO_SERVICE("scm-po-service"),
        MD_SERVICE("md-service"),
        FM_SERVICE("fm-service");

        private final String value;

        Application(String value) {
            this.value = value;
        }
    }

    public enum Mapping {
        PUR_ORG, PUR_GROUP, EMPLOYEE, ORG
    }

    public enum ReaderType {
        excel, rest, list
    }

    public enum LotSplitType {
        UNIT,      // Tách theo số lượng cụ thể
        PERCENT    // Tách theo tỷ lệ phần trăm
    }


    /**
     * GRN - Goods Receipt Note Phiếu nhập kho
     * GI - Goods Issue Xuất kho
     * ADJUSTMENT - Điều chỉnh tồn kho
     * TRANSFER - Điều chuyển
     * SPLIT - Tách lot
     * MERGE - Gộp lot
     * CREATE - Tạo lot mới
     */
    public enum InventoryType {
        GRN, GI, ADJUSTMENT, TRANSFER, SPLIT, MERGE, CREATE
    }


    @Getter
    public enum TransactionType {
        AP_AS("AP-AS"), // Tai san
        LOT("LOT"),
        ADJUSTMENT("ADJUSTMENT");

        private final String value;

        TransactionType(String value) {
            this.value = value;
        }

        public static TransactionType fromValue(String value) {
            for (TransactionType transactionType : TransactionType.values()) {
                if (transactionType.getValue().equalsIgnoreCase(value)) {
                    return transactionType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_transaction_type_value, value);
        }
    }

    public enum Command {
        INCREASE, DECREASE
    }

    /**
     * CREATE - Tạo lô mới
     * MERGE - Gộp lô
     * SPLIT - Tách lô
     * TRANSFER - Điều chuyển từ lô tới lô
     * CLOSE - Đóng lô
     * ADJUSTMENT - Điều chỉnh lô
     */
    public enum LotAction {
        CREATE, MERGE, SPLIT, TRANSFER, CLOSE, ADJUSTMENT
    }


    /**
     * common - quy tắc sinh mã chung
     * per_object - quy tắc cho từng đối tượng
     */
    public enum SequencePolicy {
        common, per_object
    }

    public enum SequenceReset {
        daily, none, over_max_sequence
    }

    public enum TransactionCode {
        _PRT_, _POT_, _GRT_
    }

    @Getter
    public enum Entity {
        pr_header("pr_header"),
        pr_transaction("pr_transaction"),
        po_header("po_header"),
        po_transaction("po_transaction"),
        gr_header("gr_header"),
        gr_transaction("gr_transaction"),
        price_list_header("price_list_header"),
        price_list_transaction("price_list_transaction"),
        ref_usage("ref_usage"),
        quotation("quotation"),
        quotation_detail("quotation_detail");

        private final String value;

        Entity(String value) {
            this.value = value;
        }

        public static Entity fromValue(String value) {
            for (Entity entity : Entity.values()) {
                if (entity.getValue().equalsIgnoreCase(value)) {
                    return entity;
                }
            }
            throw new BusinessException(ValidationCode.not_found_entity_value, value);
        }
    }

    public enum LogSyncDataStatus {
        APPROVED, ERROR, INIT, SUCCESS
    }

    @Getter
    public enum ItemType {
        item("item"), // Hang hoa
        asset("asset"), // Tai san
        service("service"), // Dich vu / Chi phi
        raw_material("raw_material"), // Nguyen vat lieu
        semi_finished("semi_finished"), // Ban thanh pham
        finished_goods("finished_goods"), // Thanh pham
        tools_equipment("tools_equipment"); // Cong cu, dung cu

        private final String value;

        ItemType(String value) {
            this.value = value;
        }

        public static boolean isAssetOrService(String value) {
            if (value == null) {
                return false;
            }
            return asset.value.equalsIgnoreCase(value) || service.value.equalsIgnoreCase(value);
        }

        public static boolean isItem(String value) {
            if (value == null) {
                return false;
            }
            return item.value.equalsIgnoreCase(value);
        }
    }

    @Getter
    public enum BusinessStatus {
        CLOSE("close"), // Dong
        PARTIAL("partial"), // Mot phan
        OPEN("open"); // Mo

        private final String value;

        BusinessStatus(String value) {
            this.value = value;
        }

    }

    @Getter
    public enum BusinessIntegrationField {
        ITEM_GROUP_SCM("itemGroupScm"),
        COMMITMENT_ITEM("commitmentItemCode");

        private final String value;

        BusinessIntegrationField(String value) {
            this.value = value;
        }
    }

    @Getter
    public enum BusinessType {
        PR("PR"),
        PO("PO"),
        GR("GR"),
        GR_PO("GR-PO"),
        GI_RET("GI-RET"),
        PRICE_LIST("PRICE-LIST"),
        QUOTATION("QUOTATION");

        private final String value;

        BusinessType(String value) {
            this.value = value;
        }

        public static BusinessType fromValue(String value) {
            for (BusinessType businessType : BusinessType.values()) {
                if (businessType.getValue().equalsIgnoreCase(value)) {
                    return businessType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_business_type_value, value);
        }
    }

    @Getter
    public enum ExportType {
        WORD(
                "WORD",
                List.of(".doc", ".docx"),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        ),

        EXCEL(
                "EXCEL",
                List.of(".xlsx", ".xls"),
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        );

        private final String value;
        private final List<String> extensions;
        private final String contentType;

        ExportType(String value, List<String> extensions, String contentType) {
            this.value = value;
            this.extensions = extensions;
            this.contentType = contentType;
        }

        public static ExportType fromValue(String value) {
            for (ExportType t : values()) {
                if (t.value.equalsIgnoreCase(value)) {
                    return t;
                }
            }
            throw new BusinessException(ValidationCode.not_found_export_type_value, value);
        }

        public String defaultExtension() {
            return extensions.getFirst();
        }

        public static List<String> getExtensionsByValue(String value) {
            return Arrays.stream(values())
                    .filter(t -> t.value.equalsIgnoreCase(value))
                    .findFirst()
                    .map(ExportType::getExtensions)
                    .orElseThrow(() ->
                            new BusinessException(ValidationCode.not_found_export_type_value, value)
                    );
        }
    }

    public enum AttachmentAction {
        fill, toPdf, topdf
    }

    public enum ActionType {
        SEND,
        APPROVED
    }

    public enum Permission {
        READ_ONLY,
        READ_GROUP
    }

    @Getter
    public enum TemplateType {
        PR("PO_PR"), // Yeu cau mua hang
        PO("PO_PO"), // Don mua hang
        GR("PO_GR"); // Lenh nhap hang

        private final String value;

        TemplateType(String value) {
            this.value = value;
        }

        public static TemplateType fromValue(String value) {
            for (TemplateType templateType : TemplateType.values()) {
                if (templateType.getValue().equalsIgnoreCase(value)) {
                    return templateType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_template_type_value, value);
        }
    }

    @Getter
    public enum GenCodeType {
        TRANSTYPE("TRANSTYPE"),
        PR_HEADER("PR_HEADER"),
        PO_HEADER("PO_HEADER"),
        GR_HEADER("GR_HEADER");

        private final String value;

        GenCodeType(String value) {
            this.value = value;
        }

        public static GenCodeType fromValue(String value) {
            for (GenCodeType genCodeType : GenCodeType.values()) {
                if (genCodeType.getValue().equalsIgnoreCase(value)) {
                    return genCodeType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_gen_code_type_value, value);
        }
    }

    @Getter
    public enum Symbol {
        SLASH("/", "slash"),
        COLON(":", "colon"),
        DOT(".", "dot"),
        COMMA(",", "comma"),
        HASHTAG("#", "hashtag"),
        UNDERSCORE("_", "underscore");

        private final String value;
        private final String name;

        Symbol(String value, String name) {
            this.value = value;
            this.name = name;
        }

        public static Symbol fromValue(String value) {
            for (Symbol s : values()) {
                if (s.value.equals(value)) return s;
            }
            throw new BusinessException(ValidationCode.not_found_symbol_value, value);
        }
    }

    @Getter
    public enum EntityType {
        pr_header("pr_header"), // Phieu nhap Yeu cau mua hang
        pr_transaction("pr_transaction"), // Giao dich Yeu cau mua hang
        po_header("po_header"), // Phieu nhap Yeu cau dat hang
        po_transaction("po_transaction"), // Giao dich Yeu cau dat hang
        gr_header("gr_header"), // Phieu nhap Yeu cau dat hang
        gr_transaction("gr_transaction"), // Giao dich Yeu cau dat hang
        price_list_header("price_list_header"), // Phieu bao gia
        price_list_transaction("price_list_transaction"), // Giao dich bao gia
        quotation("quotation"), // ...
        quotation_detail("quotation_detail"); // ...

        private final String value;

        EntityType(String value) {
            this.value = value;
        }

        public static EntityType fromValue(String value) {
            for (EntityType entityType : EntityType.values()) {
                if (entityType.getValue().equalsIgnoreCase(value)) {
                    return entityType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_entity_type_value, value);
        }
    }

    @Getter
    public enum ToleranceType {
        over_delivery("over_delivery"),   // Cho vượt %
        missing_delivery("missing_delivery"), // Cho thiếu %
        limited("limited"),               // Không cho vượt
        unlimited("unlimited");           // Không giới hạn

        private final String value;

        ToleranceType(String value) {
            this.value = value;
        }

        public static ToleranceType getValue(String value) {
            for (ToleranceType toleranceType : ToleranceType.values()) {
                if (toleranceType.value.equalsIgnoreCase(value)) {
                    return toleranceType;
                }
            }
            return null;
        }

        public static ToleranceType fromValue(String value) {
            if (ObjectUtils.isEmpty(value)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.not_blank_tolerance_type);
            }
            for (ToleranceType toleranceType : ToleranceType.values()) {
                if (toleranceType.value.equalsIgnoreCase(value)) {
                    return toleranceType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_tolerance_type_value, value);
        }

        /**
         * Validate tolerance percent
         */
        public void validatePercent(BigDecimal percent) {
            switch (this) {
                case over_delivery:
                case missing_delivery:
                    if (percent == null) {
                        throw new BusinessException(ApplicationConstants.ValidationCode.not_blank_tolerance_rate);
                    }
                    if (percent.compareTo(BigDecimal.ZERO) < 0) {
                        throw new BusinessException(ApplicationConstants.ValidationCode.invalid_field_percent_tolerance);
                    }
                    break;

                case limited:
                case unlimited:
                    break;
            }
        }
    }

    public enum ReferenceType {
        CRITICAL,
        OPTIONAL
    }

    public enum ReferenceExpectation {
        ANY,          // Co hoac khong deu OK
        NON_EMPTY     // Phai co DATA
    }

    @Getter
    public enum PurchaseType {
        centralized("centralized"), // Mua sắm tập trung
        decentralized("decentralized"); // Bộ phận tự thực hiện

        private final String value;

        PurchaseType(String value) {
            this.value = value;
        }

        public static PurchaseType fromValue(String value) {
            for (PurchaseType purchaseType : PurchaseType.values()) {
                if (purchaseType.getValue().equalsIgnoreCase(value)) {
                    return purchaseType;
                }
            }
            throw new BusinessException(ValidationCode.not_found_purchase_type_value, value);
        }
    }

    @Getter
    public enum PricePriority {
        DEFAULT(0), // fallback
        LOW(10), // uu tien thap
        MEDIUM(20), // trung bình
        HIGH(30), // cao
        VERY_HIGH(40), // rat cao
        OVERRIDE(50); // override tuyệt đối

        private final int value;

        PricePriority(int value) {
            this.value = value;
        }
    }

    @Getter
    public enum MODULE_ID {
        GL(1L),
        AR(2L),
        INV(3L),
        FA(4L),
        AP(5L),
        ALL(6L),
        PO(7L),
        POR(-7L),
        SO(8L),
        DOR(-8L);

        private final Long value;

        MODULE_ID(Long v) {
            this.value = v;
        }

        public Long v() {
            return this.value;
        }
    }

    public enum WorkflowRootType {
        PR, PO, GR, QUOTATION
    }

    @Getter
    public enum KeyMapper {
        id("id"), code("code"), states("states"), isInit("isInit"), isComplete("isComplete"), to("to"), subject("subject"), content("content"), title("title"),
        from("from"), cid("cid"), application("application"), refId("refId"), refType("refType"), web("web"), email("email"), status("status"), type("type"),
        startDate("startDate"), endDate("endDate"), parentCode("parentCode"), data("data"), name("name"), parentId("parentId"), description("description"), keyword("keyword"),
        rootId("rootId"), task("task"), log("log"), info("info"), projectCode("projectCode"), message("message"), totalEffort("totalEffort"), percentComplete("percentComplete"),
        startTime("startTime"), endTime("endTime"), effort("effort"), percent("percent"), parent("parent"), week("week");

        final String key;

        KeyMapper(String key) {
            this.key = key;
        }
    }

    @Getter
    public enum ValidationCode implements BusinessState {
        // Báo cáo mua hàng: dùng chung cơ chế BusinessException/ValidationCode của PO.
        report_purchase_transaction_invalid_request("REPORT_PO_001", "report.purchase_transaction.invalid_request", "report.purchase_transaction.invalid_request"),
        report_purchase_transaction_ambiguous_source("REPORT_PO_003", "report.purchase_transaction.ambiguous_source", "report.purchase_transaction.ambiguous_source"),
        report_purchase_transaction_invalid_source("REPORT_PO_004", "report.purchase_transaction.invalid_source", "report.purchase_transaction.invalid_source"),

        // Common Data
        data_not_found("0001", "common.data.not_found", "common.data.not_found"),
        data_call_not_found("0002", "common.data.call.not_found", "common.data.call.not_found"),
        data_error_when_query("0003", "common.data.error.when_query", "common.data.error.when_query"),
        data_error_when_call_service("0004", "common.validate.external_service.error", "common.validate.external_service.error"),
        data_error_when_save("0005", "common.data.error.when_save", "common.data.error.when_save"),
        data_error_when_delete("0006", "common.data.error.when_delete", "common.data.error.when_delete"),
        data_error_refresh_table_view("0007", "common.data.error.refresh.table_view", "common.data.error.refresh.table_view"),
        data_save_error("0008", "common.data.save.error", "common.data.save.error"),
        data_approved("0009", "common.data.approved", "common.data.approved"),
        data_has_closed("0010", "common.data.has_closed", "common.data.has_closed"),
        data_has_closed_period("0011", "common.data.has_closed.period", "common.data.has_closed.period"),
        // Field
        field_status("0012", "common.field.status", "common.field.status"),
        field_status_approved("0013", "common.field.status.approved", "common.field.status.approved"),
        field_status_pending("0014", "common.field.status.pending", "common.field.status.pending"),
        field_status_rejected("0015", "common.field.status.rejected", "common.field.status.rejected"),
        field_status_canceled("0016", "common.field.status.canceled", "common.field.status.canceled"),
        field_status_new("0017", "common.field.status.new", "common.field.status.new"),
        // Not Change
        not_change_application("1001", "common.validate.not_change.application", "common.validate.not_change.application"),
        not_change_module("1002", "common.validate.not_change.module", "common.validate.not_change.module"),
        not_change_code("1003", "common.validate.not_change.code", "common.validate.not_change.code"),
        not_change_type("1004", "common.validate.not_change.type", "common.validate.not_change.type"),
        not_change_category_type("1005", "common.validate.not_change.category_type", "common.validate.not_change.category_type"),
        not_change_record("1006", "common.validate.not_change.record", "common.validate.not_change.record"),
        not_change_task_type("1007", "common.validate.not_change.task_type", "common.validate.not_change.task_type"),
        not_change_data("1008", "common.validate.not_change.data", "common.validate.not_change.data"),
        not_change_status("1009", "common.validate.not_change.status", "common.validate.not_change.status"),
        not_change_transaction_type("1010", "common.validate.not_change.transaction_type", "common.validate.not_change.transaction_type"),
        not_change_document_code("1011", "common.validate.not_change.document_code", "common.validate.not_change.document_code"),
        // Not Bank
        not_blank_application("1101", "common.validate.not_blank.application", "common.validate.not_blank.application"),
        not_blank_module("1102", "common.validate.not_blank.module", "common.validate.not_blank.module"),
        not_blank_code("1103", "common.validate.not_blank.code", "common.validate.not_blank.code"),
        not_blank_name("1104", "common.validate.not_blank.name", "common.validate.not_blank.name"),
        not_blank_type("1105", "common.validate.not_blank.type", "common.validate.not_blank.type"),
        not_blank_source("1106", "common.validate.not_blank.source", "common.validate.not_blank.source"),
        not_blank_description("1107", "common.validate.not_blank.description", "common.validate.not_blank.description"),
        not_blank_category_type("1108", "common.validate.not_blank.category_type", "common.validate.not_blank.category_type"),
        not_blank_entity("1109", "common.validate.not_blank.entity", "common.validate.not_blank.entity"),
        not_blank_entity_type("1110", "common.validate.not_blank.entity_type", "common.validate.not_blank.entity_type"),
        not_blank_company_id("1111", "common.validate.not_blank.company_id", "common.validate.not_blank.company_id"),
        not_blank_org_id("1112", "common.validate.not_blank.org_id", "common.validate.not_blank.org_id"),
        not_blank_emp_id("1113", "common.validate.not_blank.emp_id", "common.validate.not_blank.emp_id"),
        not_blank_ref_id("1114", "common.validate.not_blank.ref_id", "common.validate.not_blank.ref_id"),
        not_blank_ref_type("1115", "common.validate.not_blank.ref_type", "common.validate.not_blank.ref_type"),
        not_blank_group_id("1116", "common.validate.not_blank.group_id", "common.validate.not_blank.group_id"),
        not_blank_request_id("1117", "common.validate.not_blank.request_id", "common.validate.not_blank.request_id"),
        not_blank_observer_id("1118", "common.validate.not_blank.observer_id", "common.validate.not_blank.observer_id"),
        not_blank_responsible_id("1119", "common.validate.not_blank.responsible_id", "common.validate.not_blank.responsible_id"),
        not_blank_date("1120", "common.validate.not_blank.date", "common.validate.not_blank.date"),
        not_blank_start_date("1121", "common.validate.not_blank.start_date", "common.validate.not_blank.start_date"),
        not_blank_end_date("1122", "common.validate.not_blank.end_date", "common.validate.not_blank.end_date"),
        not_blank_deadline("1123", "common.validate.not_blank.deadline", "common.validate.not_blank.deadline"),
        not_blank_tolerance_type("1124", "common.validate.not_blank.tolerance_type", "common.validate.not_blank.tolerance_type"),
        not_blank_tolerance_rate("1125", "common.validate.not_blank.tolerance_rate", "common.validate.not_blank.tolerance_rate"),
        // Not Found
        not_found_type("1201", "common.validate.not_found.type", "common.validate.not_found.type"),
        not_found_type_category("1202", "common.validate.not_found.type.category", "common.validate.not_found.type.category"),
        not_found_entity_type("1203", "common.validate.not_found.entity_type", "common.validate.not_found.entity_type"),
        not_found_ref_type("1204", "common.validate.not_found.ref_type", "common.validate.not_found.ref_type"),
        not_found_task_type("1205", "common.validate.not_found.task_type", "common.validate.not_found.task_type"),
        not_found_data("1206", "common.validate.not_found.data", "common.validate.not_found.data"),
        not_found_company("1207", "common.validate.not_found.company", "common.validate.not_found.company"),
        not_found_org("1208", "common.validate.not_found.org", "common.validate.not_found.org"),
        not_found_employee("1209", "common.validate.not_found.employee", "common.validate.not_found.employee"),
        not_found_status("1210", "common.validate.not_found.status", "common.validate.not_found.status"),
        not_found_state("1211", "common.validate.not_found.state", "common.validate.not_found.state"),
        not_found_application("1212", "common.validate.not_found.application", "common.validate.not_found.application"),
        not_found_config_generate_code("1213", "common.validate.not_found.config.generate_code", "common.validate.not_found.config.generate_code"),
        not_found_data_save("1214", "common.validate.not_found.data.save", "common.validate.not_found.data.save"),
        not_found_data_save_with("1215", "common.validate.not_found.data.save_with", "common.validate.not_found.data.save_with"),
        not_found_data_delete("1216", "common.validate.not_found.data.delete", "common.validate.not_found.data.delete"),
        not_found_data_parent("1217", "common.validate.not_found.data.parent", "common.validate.not_found.data.parent"),
        not_found_template("1218", "common.validate.not_found.template", "common.validate.not_found.template"),
        not_found_file("1219", "common.validate.not_found.file", "common.validate.not_found.file"),
        not_found_file_clone("1220", "common.validate.not_found.file_clone", "common.validate.not_found.file_clone"),
        not_found_file_fill("1221", "common.validate.not_found.file_fill", "common.validate.not_found.file_fill"),
        not_found_file_format("1222", "common.validate.not_found.file_format", "common.validate.not_found.file_format"),
        not_found_conversion_field_fm("1223", "common.validate.not_found.conversion_field.fm", "common.validate.not_found.conversion_field.fm"),
        // Not Found - Enum lookup
        not_found_transaction_type_value("1224", "common.validate.not_found.transaction_type_value", "common.validate.not_found.transaction_type_value"),
        not_found_entity_value("1225", "common.validate.not_found.entity_value", "common.validate.not_found.entity_value"),
        not_found_business_type_value("1226", "common.validate.not_found.business_type_value", "common.validate.not_found.business_type_value"),
        not_found_export_type_value("1227", "common.validate.not_found.export_type_value", "common.validate.not_found.export_type_value"),
        not_found_template_type_value("1228", "common.validate.not_found.template_type_value", "common.validate.not_found.template_type_value"),
        not_found_gen_code_type_value("1229", "common.validate.not_found.gen_code_type_value", "common.validate.not_found.gen_code_type_value"),
        not_found_symbol_value("1230", "common.validate.not_found.symbol_value", "common.validate.not_found.symbol_value"),
        not_found_entity_type_value("1231", "common.validate.not_found.entity_type_value", "common.validate.not_found.entity_type_value"),
        not_found_tolerance_type_value("1232", "common.validate.not_found.tolerance_type_value", "common.validate.not_found.tolerance_type_value"),
        not_found_purchase_type_value("1233", "common.validate.not_found.purchase_type_value", "common.validate.not_found.purchase_type_value"),
        // Not Support
        not_support_status("1301", "common.validate.not_support.status", "common.validate.not_support.status"),
        not_support_state("1302", "common.validate.not_support.state", "common.validate.not_support.state"),
        not_support_state_alike("1303", "common.validate.not_support.state_alike", "common.validate.not_support.state_alike"),
        // Exists
        exists_code("1601", "common.validate.exists.code", "common.validate.exists.code"),
        exists_data("1602", "common.validate.exists.data", "common.validate.exists.data"),
        exists_data_detail("1602", "common.validate.exists.data_detail", "common.validate.exists.data_detail"),
        // Request
        request_invalid("1701", "common.validate.request.invalid", "common.validate.request.invalid"),
        request_required("1702", "common.validate.request.required", "common.validate.request.required"),
        request_in_workflow_or_finish("1703", "common.validate.request.workflow_or_finish", "common.validate.request.workflow_or_finish"),
        // Format
        format_field_code("1800", "common.validate.format.field_code", "common.validate.format.field_code"),
        // Invalid
        invalid_field_percent_tolerance("1900", "common.validate.invalid.field.percent.tolerance", "common.validate.invalid.field.percent.tolerance"),
        redis_lock_not_acquired("1901", "common.validate.redis_lock.not_acquired", "common.validate.redis_lock.not_acquired"),
        redis_lock_interrupted("1902", "common.validate.redis_lock.interrupted", "common.validate.redis_lock.interrupted"),
        redis_lock_retry_exhausted("1903", "common.validate.redis_lock.retry_exhausted", "common.validate.redis_lock.retry_exhausted"),
        // Workflow
        workflow_config_not_found("2101", "workflow_config.validate.not_found", "workflow_config.validate.not_found"),
        workflow_config_not_blank_code("2102", "workflow_config.validate.not_blank.code", "workflow_config.validate.not_blank.code"),
        workflow_config_not_blank_type("2103", "workflow_config.validate.not_blank.type", "workflow_config.validate.not_blank.type"),
        // PR Header
        pr_header_not_found("3000", "pr_header.validate.not_found", "pr_header.validate.not_found"),
        pr_header_validate_not_found_check_period("3001", "pr_header.validate.not_found.check_period", "pr_header.validate.not_found.check_period"),
        pr_header_not_blank_transaction("3100", "pr_header.validate.not_blank.transaction", "pr_header.validate.not_blank.transaction"),
        pr_header_not_blank_type("3101", "pr_header.validate.not_blank.type", "pr_header.validate.not_blank.type"),
        pr_header_not_blank_trans_code("3102", "pr_header.validate.not_blank.trans_code", "pr_header.validate.not_blank.trans_code"),
        pr_header_not_blank_trans_type("3103", "pr_header.validate.not_blank.trans_type", "pr_header.validate.not_blank.trans_type"),
        pr_header_not_blank_exchange_rate("3104", "pr_header.validate.not_blank.exchange_rate", "pr_header.validate.not_blank.exchange_rate"),
        pr_header_not_blank_currency("3105", "pr_header.validate.not_blank.currency", "pr_header.validate.not_blank.currency"),
        pr_header_not_blank_refer_type("3106", "pr_header.validate.not_blank.refer_type", "pr_header.validate.not_blank.refer_type"),
        pr_header_not_blank_refer_no("3107", "pr_header.validate.not_blank.refer_no", "pr_header.validate.not_blank.refer_no"),
        pr_header_not_blank_request_date("3108", "pr_header.validate.not_blank.request_date", "pr_header.validate.not_blank.request_date"),
        pr_header_not_blank_org_id("3109", "pr_header.validate.not_blank.org_id", "pr_header.validate.not_blank.org_id"),
        pr_header_not_change_code("3200", "pr_header.validate.not_change.code", "pr_header.validate.not_change.code"),
        pr_header_exists_close("3300", "pr_header.validate.exists.close", "pr_header.validate.exists.close"),
        // PR Transaction
        pr_transaction_not_found("4000", "pr_transaction.validate.not_found", "pr_transaction.validate.not_found"),
        pr_transaction_not_found_item("4001", "pr_transaction.validate.not_found.item", "pr_transaction.validate.not_found.item"),
        pr_transaction_not_found_unit("4002", "pr_transaction.validate.not_found.unit", "pr_transaction.validate.not_found.unit"),
        pr_transaction_not_found_warehouse("4003", "pr_transaction.validate.not_found.warehouse", "pr_transaction.validate.not_found.warehouse"),
        pr_transaction_not_found_org("4004", "pr_transaction.validate.not_found.org", "pr_transaction.validate.not_found.org"),
        pr_transaction_not_blank_item("4100", "pr_transaction.validate.not_blank.item", "pr_transaction.validate.not_blank.item"),
        pr_transaction_not_blank_quantity("4101", "pr_transaction.validate.not_blank.quantity", "pr_transaction.validate.not_blank.quantity"),
        pr_transaction_not_blank_unit("4102", "pr_transaction.validate.not_blank.unit", "pr_transaction.validate.not_blank.unit"),
        pr_transaction_not_blank_unit_cost("4103", "pr_transaction.validate.not_blank.unit_cost", "pr_transaction.validate.not_blank.unit_cost"),
        // PO Header
        po_header_not_found("5000", "po_header.validate.not_found", "po_header.validate.not_found"),
        // TASK-008789 — Sửa đổi đơn đã phê duyệt.
        po_adjust_only_approved("5090", "po_header.validate.adjust.only_approved", "po_header.validate.adjust.only_approved"),
        po_adjust_already_synced_sap("5091", "po_header.validate.adjust.already_synced_sap", "po_header.validate.adjust.already_synced_sap"),
        po_header_validate_not_found_check_period("5001", "po_header.validate.not_found.check_period", "po_header.validate.not_found.check_period"),
        po_header_not_blank_transaction("5100", "po_header.validate.not_blank.transaction", "po_header.validate.not_blank.transaction"),
        po_header_not_blank_type("5101", "po_header.validate.not_blank.type", "po_header.validate.not_blank.type"),
        po_header_not_blank_trans_code("5102", "po_header.validate.not_blank.trans_code", "po_header.validate.not_blank.trans_code"),
        po_header_not_blank_trans_type("5103", "po_header.validate.not_blank.trans_type", "po_header.validate.not_blank.trans_type"),
        po_header_not_blank_exchange_rate("5104", "po_header.validate.not_blank.exchange_rate", "po_header.validate.not_blank.exchange_rate"),
        po_header_not_blank_currency("5105", "po_header.validate.not_blank.currency", "po_header.validate.not_blank.currency"),
        po_header_not_blank_payment_term("5106", "po_header.validate.not_blank.payment_term", "po_header.validate.not_blank.payment_term"),
        po_header_not_blank_order_request_date("5107", "po_header.validate.not_blank.order_request_date", "po_header.validate.not_blank.order_request_date"),
        po_header_not_blank_order_date("5108", "po_header.validate.not_blank.order_date", "po_header.validate.not_blank.order_date"),
        po_header_not_blank_delivery_date("5109", "po_header.validate.not_blank.delivery_date", "po_header.validate.not_blank.delivery_date"),
        po_header_not_blank_supplier("5110", "po_header.validate.not_blank.supplier", "po_header.validate.not_blank.supplier"),
        po_header_not_blank_pur_org("5111", "po_header.validate.not_blank.pur_org", "po_header.validate.not_blank.pur_org"),
        po_header_not_blank_pur_group("5112", "po_header.validate.not_blank.pur_group", "po_header.validate.not_blank.pur_group"),
        po_header_not_change_code("5200", "po_header.validate.not_change.code", "po_header.validate.not_change.code"),
        po_header_exists_close("5300", "po_header.validate.exists.close", "po_header.validate.exists.close"),
        // PO Transaction
        po_transaction_not_found("6100", "po_transaction.validate.not_found", "po_transaction.validate.not_found"),
        po_transaction_not_found_item("6101", "po_transaction.validate.not_found.item", "po_transaction.validate.not_found.item"),
        po_transaction_not_found_quantity_exchange("6102", "po_transaction.validate.not_found.quantity.exchange", "po_transaction.validate.not_found.quantity.exchange"),
        po_transaction_not_found_org("6103", "po_transaction.validate.not_found.org", "po_transaction.validate.not_found.org"),
        po_transaction_not_found_unit("6104", "po_transaction.validate.not_found.unit", "po_transaction.validate.not_found.unit"),
        po_transaction_not_found_warehouse("6105", "po_transaction.validate.not_found.warehouse", "po_transaction.validate.not_found.warehouse"),
        po_transaction_not_blank_po_header_id("6201", "po_transaction.validate.not_blank.po_header_id", "po_transaction.validate.not_blank.po_header_id"),
        po_transaction_not_blank_pr_header_id("6202", "po_transaction.validate.not_blank.po_header_id", "po_transaction.validate.not_blank.po_header_id"),
        po_transaction_not_blank_item("6203", "po_transaction.validate.not_blank.item", "po_transaction.validate.not_blank.item"),
        po_transaction_not_blank_site("6204", "po_transaction.validate.not_blank.site", "po_transaction.validate.not_blank.site"),
        po_transaction_not_blank_warehouse("6205", "po_transaction.validate.not_blank.warehouse", "po_transaction.validate.not_blank.warehouse"),
        po_transaction_not_blank_unit("6206", "po_transaction.validate.not_blank.unit", "po_transaction.validate.not_blank.unit"),
        po_transaction_not_blank_unit_cost("6207", "po_transaction.validate.not_blank.unit_cost", "po_transaction.validate.not_blank.unit_cost"),
        po_transaction_not_blank_quantity("6208", "po_transaction.validate.not_blank.quantity", "po_transaction.validate.not_blank.quantity"),
        po_transaction_not_blank_org_id("6209", "po_transaction.validate.not_blank.org_id", "po_transaction.validate.not_blank.org_id"),
        po_transaction_not_blank_tax_type("6210", "po_transaction.validate.not_blank.tax_type", "po_transaction.validate.not_blank.tax_type"),
        po_transaction_not_change_po_header_id("6300", "po_transaction.validate.not_change.po_header_id", "po_transaction.validate.not_change.po_header_id"),
        po_transaction_not_change_pr_header_id("6301", "po_transaction.validate.not_change.pr_header_id", "po_transaction.validate.not_change.pr_header_id"),
        po_transaction_not_change_pr_transaction_id("6302", "po_transaction.validate.not_change.pr_transaction_id", "po_transaction.validate.not_change.pr_transaction_id"),
        po_transaction_check_exceed_received_quantity("6400", "po_transaction.validate.check_exceed.received_quantity", "po_transaction.validate.check_exceed.received_quantity"),
        po_transaction_check_pr_same_type("6401", "po_transaction.validate.check_pr.same.type", "po_transaction.validate.check_pr.same.type"),
        po_transaction_check_exceed_pr_tolerance("6402", "po_transaction.validate.check_exceed.pr_tolerance", "po_transaction.validate.check_exceed.pr_tolerance"),
        // GRN Header
        gr_header_not_found("7000", "gr_header.validate.not_found", "gr_header.validate.not_found"),
        gr_header_not_found_transaction("7001", "gr_header.validate.not_found.transaction", "gr_header.validate.not_found.transaction"),
        gr_header_not_found_transaction_type("7002", "gr_header.validate.not_found.transaction_type", "gr_header.validate.not_found.transaction_type"),
        gr_header_not_found_trans_code("7003", "gr_header.validate.not_found.trans_code", "gr_header.validate.not_found.trans_code"),
        gr_header_validate_not_found_check_period("7004", "gr_header.validate.not_found.check_period", "gr_header.validate.not_found.check_period"),
        gr_header_not_blank_transaction("7100", "gr_header.validate.not_blank.transaction", "gr_header.validate.not_blank.transaction"),
        gr_header_not_blank_type("7101", "gr_header.validate.not_blank.type", "gr_header.validate.not_blank.type"),
        gr_header_not_blank_trans_code("7102", "gr_header.validate.not_blank.trans_code", "gr_header.validate.not_blank.trans_code"),
        gr_header_not_blank_exchange_rate("7103", "gr_header.validate.not_blank.exchange_rate", "gr_header.validate.not_blank.exchange_rate"),
        gr_header_not_blank_currency("7104", "gr_header.validate.not_blank.currency", "gr_header.validate.not_blank.currency"),
        gr_header_not_blank_period("7105", "gr_header.validate.not_blank.period", "gr_header.validate.not_blank.period"),
        gr_header_not_blank_ref_code("7106", "gr_header.validate.not_blank.ref_code", "gr_header.validate.not_blank.ref_code"),
        gr_header_not_blank_site("7107", "gr_header.validate.not_blank.site", "gr_header.validate.not_blank.site"),
        gr_header_not_blank_document_date("7108", "gr_header.validate.not_blank.document_date", "gr_header.validate.not_blank.document_date"),
        gr_header_not_change_code("7200", "gr_header.validate.not_change.code", "gr_header.validate.not_change.code"),
        gr_header_not_change_ref_code("7201", "gr_header.validate.not_change.ref_code", "gr_header.validate.not_change.ref_code"),
        gr_header_not_change_trans_code("7202", "gr_header.validate.not_change.trans_code", "gr_header.validate.not_change.trans_code"),
        gr_header_exists_trans_code("7203", "gr_header.validate.exists.ref_code", "gr_header.validate.exists.ref_code"),
        gr_header_exists_close("7204", "gr_header.validate.exists.close", "gr_header.validate.exists.close"),
        gr_header_check_value_ref_site("7205", "gr_header.validate.check_value.ref.site", "gr_header.validate.check_value.ref.site"),
        gr_header_gi_return_invalid_source_status("7206", "gr_header.validate.gi_return.invalid_source_status", "gr_header.validate.gi_return.invalid_source_status"),
        gr_header_inventory_cancel_in_use("7210", "gr_header.validate.inventory_cancel.in_use", "gr_header.validate.inventory_cancel.in_use"),
        // PO Transaction
        gr_transaction_not_found("8100", "gr_transaction.validate.not_found", "gr_transaction.validate.not_found"),
        gr_transaction_not_found_item("8101", "gr_transaction.validate.not_found.item", "gr_transaction.validate.not_found.item"),
        gr_transaction_not_found_quantity_exchange("8102", "gr_transaction.validate.not_found.quantity.exchange", "gr_transaction.validate.not_found.quantity.exchange"),
        gr_transaction_not_found_org("8103", "gr_transaction.validate.not_found.org", "gr_transaction.validate.not_found.org"),
        gr_transaction_not_found_unit("8104", "gr_transaction.validate.not_found.unit", "gr_transaction.validate.not_found.unit"),
        gr_transaction_not_found_warehouse("8105", "gr_transaction.validate.not_found.warehouse", "gr_transaction.validate.not_found.warehouse"),
        gr_transaction_not_blank_id("8200", "gr_transaction.validate.not_blank.id", "gr_transaction.validate.not_blank.id"),
        gr_transaction_not_blank_gr_header_id("8201", "gr_transaction.validate.not_blank.gr_header_id", "gr_transaction.validate.not_blank.gr_header_id"),
        gr_transaction_not_blank_po_header_id("8201", "gr_transaction.validate.not_blank.po_header_id", "gr_transaction.validate.not_blank.po_header_id"),
        gr_transaction_not_blank_po_transaction_id("8201", "gr_transaction.validate.not_blank.po_transaction_id", "gr_transaction.validate.not_blank.po_transaction_id"),
        gr_transaction_not_blank_type("8202", "gr_transaction.validate.not_blank.type", "gr_transaction.validate.not_blank.type"),
        gr_transaction_not_blank_item("8203", "gr_transaction.validate.not_blank.item", "gr_transaction.validate.not_blank.item"),
        gr_transaction_not_blank_site("8204", "gr_transaction.validate.not_blank.site", "gr_transaction.validate.not_blank.site"),
        gr_transaction_not_blank_warehouse("8205", "gr_transaction.validate.not_blank.warehouse", "gr_transaction.validate.not_blank.warehouse"),
        gr_transaction_not_blank_unit("8206", "gr_transaction.validate.not_blank.unit", "gr_transaction.validate.not_blank.unit"),
        gr_transaction_not_blank_unit_cost("8207", "gr_transaction.validate.not_blank.unit_cost", "gr_transaction.validate.not_blank.unit_cost"),
        gr_transaction_not_blank_quantity("8208", "gr_transaction.validate.not_blank.quantity", "gr_transaction.validate.not_blank.quantity"),
        gr_transaction_not_blank_ref_code("8209", "gr_transaction.validate.not_blank.ref_code", "gr_transaction.validate.not_blank.ref_code"),
        gr_transaction_not_change_gr_header_id("8300", "gr_transaction.validate.not_change.gr_header_id", "gr_transaction.validate.not_change.gr_header_id"),
        gr_transaction_not_change_po_header_id("8301", "gr_transaction.validate.not_change.po_header_id", "gr_transaction.validate.not_change.po_header_id"),
        gr_transaction_not_change_po_transaction_id("8302", "gr_transaction.validate.not_change.po_transaction_id", "gr_transaction.validate.not_change.po_transaction_id"),
        gr_transaction_concurrent_update("8303", "gr_transaction.validate.concurrent_update", "gr_transaction.validate.concurrent_update"),
        gr_transaction_gi_return_ref_not_belong("8400", "gr_transaction.validate.gi_return.ref_not_belong", "gr_transaction.validate.gi_return.ref_not_belong"),
        gr_transaction_gi_return_exceed_quantity("8401", "gr_transaction.validate.gi_return.exceed_quantity", "gr_transaction.validate.gi_return.exceed_quantity"),
        gr_transaction_gi_return_ref_not_found("8402", "gr_transaction.validate.gi_return.ref_not_found", "gr_transaction.validate.gi_return.ref_not_found"),
        // Ref Usage
        ref_usage_validate_not_found("9000", "ref_usage.validate.not_found", "ref_usage.validate.not_found"),
        ref_usage_validate_not_found_source("9001", "ref_usage.validate.not_found.source", "ref_usage.validate.not_found.source"),
        ref_usage_validate_not_found_source_with_key("9002", "ref_usage.validate.not_found.source_with_key", "ref_usage.validate.not_found.source_with_key"),
        ref_usage_validate_not_found_item("9003", "ref_usage.validate.not_found.item", "ref_usage.validate.not_found.item"),
        ref_usage_validate_not_found_item_with_id("9004", "ref_usage.validate.not_found.item_with_id", "ref_usage.validate.not_found.item_with_id"),
        ref_usage_validate_not_found_item_with_code("9005", "ref_usage.validate.not_found.item_with_code", "ref_usage.validate.not_found.item_with_code"),
        ref_usage_validate_not_found_item_exchange("9006", "ref_usage.validate.not_found.item_exchange", "ref_usage.validate.not_found.item_exchange"),
        ref_usage_validate_not_found_item_exchange_detail("9007", "ref_usage.validate.not_found.item_exchange_detail", "ref_usage.validate.not_found.item_exchange_detail"),
        ref_usage_validate_unit_mismatch("9008", "ref_usage.validate.unit_mismatch", "ref_usage.validate.unit_mismatch"),
        ref_usage_validate_not_blank_source_type("9100", "ref_usage.validate.not_blank.source_type", "ref_usage.validate.not_blank.source_type"),
        ref_usage_validate_not_blank_source_code("9101", "ref_usage.validate.not_blank.source_code", "ref_usage.validate.not_blank.source_code"),
        ref_usage_validate_not_blank_target_type("9102", "ref_usage.validate.not_blank.target_type", "ref_usage.validate.not_blank.target_type"),
        ref_usage_validate_not_blank_target_code("9103", "ref_usage.validate.not_blank.target_code", "ref_usage.validate.not_blank.target_code"),
        ref_usage_validate_not_blank_target_item("9104", "ref_usage.validate.not_blank.target_item", "ref_usage.validate.not_blank.target_item"),
        ref_usage_validate_not_blank_target_unit("9105", "ref_usage.validate.not_blank.target_unit", "ref_usage.validate.not_blank.target_unit"),
        ref_usage_validate_not_blank_source_unit("9106", "ref_usage.validate.not_blank.source_unit", "ref_usage.validate.not_blank.source_unit"),
        ref_usage_validate_not_blank_item_base_unit("9107", "ref_usage.validate.not_blank.item_base_unit", "ref_usage.validate.not_blank.item_base_unit"),
        ref_usage_validate_exists_data("9200", "ref_usage_validate.exists.data", "ref_usage_validate.exists.data"),
        ref_usage_validate_exists_data_with_key("9201", "ref_usage_validate.exists.data.with.key", "ref_usage_validate.exists.data.with.key"),
        ref_usage_validate_check_value_quantity("9300", "ref_usage.validate.check_value.quantity", "ref_usage.validate.check_value.quantity"),
        ref_usage_validate_check_value_remain_quantity("9302", "ref_usage.validate.check_value.remain_quantity", "ref_usage.validate.check_value.remain_quantity"),
        ref_usage_validate_check_value_cancel_overflow("9303", "ref_usage.validate.check_value.cancel_overflow", "ref_usage.validate.check_value.cancel_overflow"),
        // Quotation
        quotation_not_found("10000", "quotation.validate.not_found", "quotation.validate.not_found"),
        quotation_not_found_supplier("10001", "quotation.validate.not_found.supplier", "quotation.validate.not_found.supplier"),
        quotation_not_blank_detail("11000", "quotation.validate.not_blank.detail", "quotation.validate.not_blank.detail"),
        quotation_not_blank_supplier("11002", "quotation.validate.not_blank.supplier", "quotation.validate.not_blank.supplier"),
        quotation_not_blank_currency("11003", "quotation.validate.not_blank.currency", "quotation.validate.not_blank.currency"),
        quotation_not_blank_exchange_rate("11004", "quotation.validate.not_blank.exchange_rate", "quotation.validate.not_blank.exchange_rate"),
        quotation_not_change_code("12000", "quotation.validate.not_change.code", "quotation.validate.not_change.code"),
        // Quotation Detail
        quotation_detail_not_found("20000", "quotation_detail.validate.not_found", "quotation_detail.validate.not_found"),
        quotation_detail_not_found_item("20001", "quotation_detail.validate.not_found.item", "quotation_detail.validate.not_found.item"),
        quotation_detail_not_found_unit("20002", "quotation_detail.validate.not_found.unit", "quotation_detail.validate.not_found.unit"),
        quotation_detail_not_found_warehouse("20003", "quotation_detail.validate.not_found.warehouse", "quotation_detail.validate.not_found.warehouse"),
        quotation_detail_not_found_org("20004", "quotation_detail.validate.not_found.org", "quotation_detail.validate.not_found.org"),
        quotation_detail_not_blank_item("21000", "quotation_detail.validate.not_blank.item", "quotation_detail.validate.not_blank.item"),
        quotation_detail_not_blank_quantity("21001", "quotation_detail.validate.not_blank.quantity", "quotation_detail.validate.not_blank.quantity"),
        quotation_detail_not_blank_unit("21002", "quotation_detail.validate.not_blank.unit", "quotation_detail.validate.not_blank.unit"),
        quotation_detail_not_blank_unit_cost("21003", "quotation_detail.validate.not_blank.unit_cost", "quotation_detail.validate.not_blank.unit_cost"),
        // Price List Header
        price_list_header_not_found("31000", "price_list_header.validate.not_found", "price_list_header.validate.not_found"),
        price_list_header_not_found_supplier("31101", "price_list_header.validate.not_found.supplier", "price_list_header.validate.not_found.supplier"),
        price_list_header_not_found_pur_type_with_code("31102", "price_list_header.validate.not_found.pur_type_with_code", "price_list_header.validate.not_found.pur_type_with_code"),
        price_list_header_not_blank_transaction("31200", "price_list_header.validate.not_blank.transaction", "price_list_header.validate.not_blank.transaction"),
        price_list_header_not_blank_supplier("31201", "price_list_header.validate.not_blank.supplier", "price_list_header.validate.not_blank.supplier"),
        price_list_header_not_blank_from_effective_date("31201", "price_list_header.validate.not_blank.from_effective_date", "price_list_header.validate.not_blank.from_effective_date"),
        price_list_header_not_blank_to_effective_date("31201", "price_list_header.validate.not_blank.to_effective_date", "price_list_header.validate.not_blank.to_effective_date"),
        price_list_header_change_code("31300", "price_list_header.validate.not_change.code", "price_list_header.validate.not_change.code"),
        price_list_header_exists_code("31400", "price_list_header.validate.exists.code", "price_list_header.validate.exists.code"),
        price_list_header_invalid_equals_effective_date("31500", "price_list_header.validate.invalid.equals.effective_date", "price_list_header.validate.invalid.equals.effective_date"),
        price_list_header_invalid_overlaps_effective_date("31501", "price_list_header.validate.invalid.overlaps.effective_date", "price_list_header.validate.invalid.overlaps.effective_date"),
        price_list_header_invalid_overlaps_effective_date_supplier("31502", "price_list_header.validate.invalid.overlaps.effective_date.supplier", "price_list_header.validate.invalid.overlaps.effective_date.supplier"),
        price_list_header_invalid_priority("31503", "price_list_header.validate.invalid.priority", "price_list_header.validate.invalid.priority"),
        // Price List Transaction
        price_list_transaction_not_found("32000", "price_list_transaction.validate.not_found", "price_list_transaction.validate.not_found"),
        price_list_transaction_not_found_item("32001", "price_list_transaction.validate.not_found.item", "price_list_transaction.validate.not_found.item"),
        price_list_transaction_not_found_warehouse("32002", "price_list_transaction.validate.not_found.warehouse", "price_list_transaction.validate.not_found.warehouse"),
        price_list_transaction_not_found_site("32003", "price_list_transaction.validate.not_found.site", "price_list_transaction.validate.not_found.site"),
        price_list_transaction_not_found_unit("32004", "price_list_transaction.validate.not_found.unit", "price_list_transaction.validate.not_found.unit"),
        price_list_transaction_not_blank_item("32100", "price_list_transaction.validate.not_blank.item", "price_list_transaction.validate.not_blank.item"),
        price_list_transaction_not_blank_warehouse("32101", "price_list_transaction.validate.not_blank.warehouse", "price_list_transaction.validate.not_blank.warehouse"),
        price_list_transaction_not_blank_site("32102", "price_list_transaction.validate.not_blank.site", "price_list_transaction.validate.not_blank.site"),
        price_list_transaction_not_blank_unit("32103", "price_list_transaction.validate.not_blank.unit", "price_list_transaction.validate.not_blank.unit"),
        price_list_transaction_not_blank_unit_cost("32104", "price_list_transaction.validate.not_blank.unit_cost", "price_list_transaction.validate.not_blank.unit_cost"),
        price_list_transaction_exists_data_item("32200", "price_list_transaction.validate.exists_data.item", "price_list_transaction.validate.exists_data.item"),
        price_list_transaction_exists_data_item_supplier("32201", "price_list_transaction.validate.exists_data.item.supplier", "price_list_transaction.validate.exists_data.item.supplier"),
        // Category
        category_not_found("40000", "category.validate.not_found", "category.validate.not_found"),
        category_not_blank_code("41000", "category.validate.not_blank.code", "category.validate.not_blank.code"),
        category_not_blank_name("41001", "category.validate.not_blank.name", "category.validate.not_blank.name"),
        category_not_blank_type("41002", "category.validate.not_blank.type", "category.validate.not_blank.type"),
        category_exists_code("42000", "category.validate.exists.code", "category.validate.exists.code"),
        // Pur Type
        pur_type_not_found("50000", "pur_type.validate.not_found", "pur_type.validate.not_found"),
        pur_type_not_found_type("50001", "pur_type.validate.not_found.type", "pur_type.validate.not_found.type"),
        pur_type_not_blank_code("51000", "pur_type.validate.not_blank.code", "pur_type.validate.not_blank.code"),
        pur_type_not_blank_name("51001", "pur_type.validate.not_blank.name", "pur_type.validate.not_blank.name"),
        pur_type_not_blank_type("51002", "pur_type.validate.not_blank.type", "pur_type.validate.not_blank.type"),
        pur_type_exists_code("52000", "pur_type.validate.exists.code", "pur_type.validate.exists.code"),
        // Pur Group
        pur_group_not_found("60000", "pur_group.validate.not_found", "pur_group.validate.not_found"),
        pur_group_not_blank_code("61000", "pur_group.validate.not_blank.code", "pur_group.validate.not_blank.code"),
        pur_group_not_blank_name("61001", "pur_group.validate.not_blank.name", "pur_group.validate.not_blank.name"),
        pur_group_exists_code("62000", "pur_group.validate.exists.code", "pur_group.validate.exists.code"),
        // Pur Org
        pur_org_not_found("70000", "pur_org.validate.not_found", "pur_org.validate.not_found"),
        pur_org_not_blank_code("71000", "pur_org.validate.not_blank.code", "pur_org.validate.not_blank.code"),
        pur_org_not_blank_name("71001", "pur_org.validate.not_blank.name", "pur_org.validate.not_blank.name"),
        pur_org_exists_code("72000", "pur_org.validate.exists.code", "pur_org.validate.exists.code"),
        //
        // Common validation codes
        import_error("3000", "import_error", "import_error"),
        not_found("3001", "not_found", "not_found"),
        entity_not_found("3002", "entity_not_found", "entity_not_found"),

        // Workflow validation codes
        type_required("3013", "type_required", "type_required"),
        workflow_code_required("3014", "workflow_code_required", "workflow_code_required"),
        entity_required("3015", "entity_required", "entity_required"),
        config_duplicate("3016", "config_duplicate", "config_duplicate"),
        not_found_config_workflow("3017", "not_found_config_workflow", "not_found_config_workflow"),

        // CodeGenerator validation codes
        invalid_code_pattern("3018", "invalid_code_pattern", "invalid_code_pattern"),
        code_generator_already_exists("3019", "code_generator_already_exists", "code_generator_already_exists"),
        generator_not_found("3021", "generator_not_found", "generator_not_found"),
        dynamic_generator_exists_but_not_found("3022", "dynamic_generator_exists_but_not_found", "dynamic_generator_exists_but_not_found"),

        // Calculator validation codes
        calculator_method_not_found("3020", "calculator_method_not_found", "calculator_method_not_found"),

        // Model validation codes
        invalid_generator_type("3023", "invalid_generator_type", "invalid_generator_type"),
        entity_cannot_be_null("3024", "entity_cannot_be_null", "entity_cannot_be_null"),
        invalid_generator_state("3025", "invalid_generator_state", "invalid_generator_state"),
        pattern_cannot_be_null("3026", "pattern_cannot_be_null", "pattern_cannot_be_null"),
        invalid_sequence_config("3027", "invalid_sequence_config", "invalid_sequence_config"),

        // DeliveryTerms validation codes
        delivery_terms_type_code_exists("3028", "delivery_terms_type_code_exists", "delivery_terms_type_code_exists"),
        delivery_terms_code_required("3029", "delivery_terms_code_required", "delivery_terms_code_required"),
        delivery_terms_type_required("3030", "delivery_terms_type_required", "delivery_terms_type_required"),
        delivery_terms_not_found("3031", "delivery_terms_not_found", "delivery_terms_not_found"),

        // FM Service error
        gr_inventory_progress_conflict("7096", "gr_inventory.progress.conflict", "gr_inventory.progress.conflict"),
        gr_inventory_fm_not_closed("7092", "gr_inventory.fm.not_closed", "gr_inventory.fm.not_closed"),
        gr_inventory_reversal_review("7093", "gr_inventory.reversal.review", "gr_inventory.reversal.review"),
        error_fm_service("3032", "common.validate.error.fm_service", "common.validate.error.fm_service"),

        // GR Header - not found ref code (with param)
        gr_header_not_found_ref_code_param("7007", "gr_header.validate.not_found.ref_code_param", "gr_header.validate.not_found.ref_code_param"),

        // Stavian - Incoterm validation
        stavian_incoterm_version_required("5500", "stavian.validate.incoterm.version_required", "stavian.validate.incoterm.version_required"),
        stavian_incoterm_term_invalid_version("5501", "stavian.validate.incoterm.term_invalid_version", "stavian.validate.incoterm.term_invalid_version"),

        // PO Header Extension
        po_header_extension_not_found_module("5502", "po_header_extension.validate.not_found.module", "po_header_extension.validate.not_found.module"),

        // PO Transaction Extension (BE Task 2 — sta_po_transaction_ext)
        po_transaction_extension_not_found_module("5507", "po_transaction_extension.validate.not_found.module", "po_transaction_extension.validate.not_found.module"),

        // Stavian - Cam kết mua / Đơn bán hàng (BE Task 8 — vượt SL còn lại, param {0} = tên mặt hàng)
        stavian_po_over_contract_commitment("5510", "stavian.validate.po.over_contract_commitment", "stavian.validate.po.over_contract_commitment"),
        stavian_po_over_sales_order_remaining("5511", "stavian.validate.po.over_sales_order_remaining", "stavian.validate.po.over_sales_order_remaining"),

        // Stavian - Required field theo PO type (param {0} = tên field bị thiếu)
        stavian_required_field_missing("5514", "stavian.validate.field.required", "stavian.validate.field.required"),

        // Company Module Config
        company_module_config_not_found_module_code("5503", "company_module_config.validate.not_found.module_code", "company_module_config.validate.not_found.module_code"),

        // Support
        support_tolerance_adjustment_only_po("5504", "support.validate.tolerance_adjustment.only_po", "support.validate.tolerance_adjustment.only_po"),
        support_not_support_type("5505", "support.validate.not_support.type", "support.validate.not_support.type"),
        support_purchase_type_adjustment_only_pr("5506", "support.validate.purchase_type_adjustment.only_pr", "support.validate.purchase_type_adjustment.only_pr"),

        // Cau hinh che do kho cua GR theo company va thoi gian.
        gr_inventory_sync_config_invalid_period("5700", "gr_inventory_sync_config.validate.invalid_period", "gr_inventory_sync_config.validate.invalid_period"),
        gr_inventory_sync_config_overlap("5701", "gr_inventory_sync_config.validate.overlap", "gr_inventory_sync_config.validate.overlap"),
        gr_inventory_sync_config_not_found("5702", "gr_inventory_sync_config.validate.not_found", "gr_inventory_sync_config.validate.not_found"),

        // Kiem tra su dung item: cung cum message cho API kiem tra don vi lien service.
        item_usage_invalid_request("ITEM_USAGE_INVALID_REQUEST", "item.validate.usage.request.invalid", "item.validate.usage.request.invalid"),
        item_usage_items_not_found("ITEM_USAGE_ITEMS_NOT_FOUND", "item.validate.usage.items.not_found", "item.validate.usage.items.not_found"),
        item_usage_resolve_failed("ITEM_USAGE_RESOLVE_FAILED", "item.validate.usage.resolve.failed", "item.validate.usage.resolve.failed"),
        item_usage_query_failed("ITEM_USAGE_QUERY_FAILED", "item.validate.usage.query.failed", "item.validate.usage.query.failed"),
        item_usage_response_invalid("ITEM_USAGE_RESPONSE_INVALID", "item.validate.usage.response.invalid", "item.validate.usage.response.invalid"),

        // Column Config
        column_config_not_found("5600", "column_config.validate.not_found", "column_config.validate.not_found"),

        // Chan trung ma san pham cung nha may, kho, vi tri tren cung 1 phieu PR/PO/GR (nhanh beta_th)
        transaction_duplicate_item_storage("5710", "transaction.validate.duplicate_item_storage", "transaction.validate.duplicate_item_storage"),
        transaction_duplicate_item_storage_multiple("5710", "transaction.validate.duplicate_item_storage.multiple", "transaction.validate.duplicate_item_storage.multiple"),
        transaction_duplicate_item_storage_entry("5710", "transaction.validate.duplicate_item_storage.entry", "transaction.validate.duplicate_item_storage.entry"),

        ;

        String code;
        String title;
        String msg;

        ValidationCode(String code, String title, String msg) {
            this.code = code;
            this.msg = msg;
            this.title = title;
        }

        ValidationCode(String msg) {
            this.msg = msg;
        }
    }
}
