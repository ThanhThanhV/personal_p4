package com.xdp.po.dto.md;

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
public class TransactionTypeDTO implements Serializable {

    private Long id;
    private String name;
    private String code;
    private String type;
    private String creditAccount;
    private String debitAccount;
    private Integer status;

    public static List<TransactionTypeDTO> of(List<Map<String, Object>> raws) {
        return raws.stream().map(TransactionTypeDTO::of).toList();
    }

    public static TransactionTypeDTO of(Map<String, Object> raw) {
        return new JsonObject(raw).mapTo(TransactionTypeDTO.class);

    }

}
