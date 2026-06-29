package com.xdp.po.stavian.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Composite key (id + companyId), mirror com.xdp.po.model.Identity ở module service.
 * KHÔNG import trực tiếp class đó — tránh circular dependency (service -> stavian -> service).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Identity implements Serializable {
    private Long id;
    private Long companyId;
}
