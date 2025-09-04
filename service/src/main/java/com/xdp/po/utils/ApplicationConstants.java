package com.xdp.po.utils;

import com.xdp.lib.utils.BusinessState;
import com.xdp.lib.utils.Constants;
import lombok.Getter;

public class ApplicationConstants extends Constants {

    public static final Integer APPROVED = 1;
    public static final Integer PENDING = 2;
    public static final Integer REJECTED = 3;
    public static final Integer CANCELED = 4;
    public static final Integer INIT = 5;
    public static final Integer ENTITY_ACTIVE = 1;
    public static final Integer ENTITY_INACTIVE = 0;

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

    /**
     * LOT
     */
    public enum TransactionType {
        LOT,ADJUSTMENT
    }

    public enum Command{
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
        // Common validation codes
        import_error("3000", "import_error", "import_error"),
        not_found("3001", "not_found", "not_found"),
        entity_not_found("3002", "entity_not_found", "entity_not_found"),
        
        // Category validation codes
        category_type_code_exits("3002", "category_type_code_exits", "category_type_code_exits"),
        category_type_required("3003", "category_type_required", "category_type_required"),
        category_code_required("3004", "category_code_required", "category_code_required"),
        category_name_required("3005", "category_name_required", "category_name_required"),
        // PurGroup validation codes
        purgroup_type_code_exits("3006", "purgroup_type_code_exits", "purgroup_type_code_exits"),
        purgroup_type_required("3007", "purgroup_type_required", "purgroup_type_required"),
        purgroup_code_required("3008", "purgroup_code_required", "purgroup_code_required"),
        
        // PurOrg validation codes
        purorg_type_code_exits("3009", "purorg_type_code_exits", "purorg_type_code_exits"),
        purorg_type_required("3010", "purorg_type_required", "purorg_type_required"),
        purorg_code_required("3010", "purorg_code_required", "purorg_code_required"),
        
        // Type validation codes
        type_code_exits("3011", "type_code_exits", "type_code_exits"),
        type_code_required("3012", "type_code_required", "type_code_required"),
        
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