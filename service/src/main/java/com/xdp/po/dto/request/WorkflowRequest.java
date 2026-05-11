package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Thông tin yêu cầu quy trình (Workflow Request) - dùng cho các thao tác phê duyệt/hủy")
public class WorkflowRequest {

    @Schema(description = "Tên người khởi tạo yêu cầu", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    String requestedBy;

    @Schema(description = "ID gốc của chứng từ (Root Document ID)", example = "634326112554496")
    Long rootId;

    @Schema(description = "ID tiến trình phê duyệt (Process Instance ID)", example = "123456789")
    Long processInstanceId;

    @Schema(description = "Trạng thái sau khi xử lý (APPROVED/REJECTED/CANCELLED)", example = "APPROVED")
    String state;

}
