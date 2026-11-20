package com.xdp.po.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Contract nội bộ đối soát Kho; số lượng theo unit của từng dòng nguồn, không cộng chéo đơn vị.
 */
public record GrInventoryProgressDTO(String code, String inventoryProgress, String closeState,
                                     String requestStatus, List<Attempt> attempts, String warehouseLogError) {
    public record Line(Long sourceTransId, String unit, Integer status, BigDecimal quantity) {
    }

    public record Attempt(Long id, Instant time, String step, String state, String message) {
    }
}
