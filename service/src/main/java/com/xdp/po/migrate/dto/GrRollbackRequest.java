package com.xdp.po.migrate.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "Danh sách mã GR cần rollback về nháp ở PO")
public class GrRollbackRequest {
    // Giữ mã cũ để tìm đúng phiếu và hủy quy trình trước khi cấp mã mới.
    @ArraySchema(minItems = 1, maxItems = 200,
            arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                    description = "Mã GR-PO đã duyệt, trim và khử trùng"),
            schema = @Schema(type = "string", minLength = 1, maxLength = 50, example = "GR-PO-20261126-000001"))
    private List<String> codes;

    // Thiếu check hoặc check=null đều được service hiểu là chỉ kiểm tra.
    @Schema(defaultValue = "true", description = "Chỉ kiểm tra, không ghi dữ liệu")
    private Boolean check = true;
}
