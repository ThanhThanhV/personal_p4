package com.xdp.po.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Identity implements Serializable {
    private Long id;
    private Long companyId;
}
