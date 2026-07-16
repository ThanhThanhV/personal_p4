package com.xdp.po.dto.md;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.vertx.core.json.JsonObject;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Loại giao dịch mua hàng")
public class TransactionTypeDTO implements Serializable {

    @Schema(description = "ID id")
    private Long id;

    @Schema(description = "Tên name")
    private String name;

    @Schema(description = "Mã code")
    private String code;

    @Schema(description = "Thông tin type")
    private String type;

    @Schema(description = "Thông tin credit account")
    private String creditAccount;

    @Schema(description = "Thông tin debit account")
    private String debitAccount;

    @Schema(description = "ID status")
    private Integer status;

    public static List<TransactionTypeDTO> of(List<Map<String, Object>> raws) {
        return raws.stream().map(TransactionTypeDTO::of).toList();
    }

    public static TransactionTypeDTO of(Map<String, Object> raw) {
        return new JsonObject(raw).mapTo(TransactionTypeDTO.class);

    }

}
