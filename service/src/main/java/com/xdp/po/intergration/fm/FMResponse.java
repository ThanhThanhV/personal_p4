package com.xdp.po.intergration.fm;

import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FMResponse {

    boolean checkFM;

    BudgetTransactionResponse budgetTransactionResponse;

    IntegratedTransactionResponse integratedTransactionResponse;

    CarryoverOrCloseResponse carryoverOrCloseResponse;

}
