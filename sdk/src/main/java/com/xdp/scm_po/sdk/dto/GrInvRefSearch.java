package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Set;

/** Snapshot nhap do kho doc tu DB cua minh; PO khong query schema kho. */
@Data
@Schema(description = "Bo loc va snapshot nhap cho query tham chieu GR tai PO")
public class GrInvRefSearch {

    @Size(max = 100)
    @Schema(description = "Ma phieu kho da duoc backend xac minh; null la tao moi", example = "INV-001")
    private String receiptCode;

    @Size(max = 100)
    @Schema(description = "GR goc/GR da chon; bat buoc voi /lines, null voi /refs la chon tu do", example = "GR-001")
    private String grCode;

    @Size(max = 200)
    @Schema(description = "Tim gan dung ma GR, khong phan biet hoa thuong", example = "GR-PO-")
    private String keyword;

    @Schema(description = "ID site tren dong GR; null hoac -1 la khong loc", example = "30")
    private Long siteId;

    @Size(max = 10000)
    @Schema(description = "Ma GR bi phieu PO day dang nhap/pending giu toan nguon; snapshot noi bo kho, toi da 10000")
    private Set<String> reservedCodes = Set.of();

    @Size(max = 5000)
    @Schema(description = "Giao dich nhap khac cua kho, toi da 5000; sourceTransId/sourceCode/unit/quantity bat buoc. Pending da co usage nen khong gui lai")
    private List<RefUsagePoDTO> drafts = List.of();
}
