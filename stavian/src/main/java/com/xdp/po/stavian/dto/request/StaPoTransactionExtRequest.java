package com.xdp.po.stavian.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StaPoTransactionExtRequest {

    @NotNull
    private Long poTransactionId;

    private Long originPointId;
    private Long destinationPointId;
    private Long incotermVersionId;
    private Long incotermTermId;
}
