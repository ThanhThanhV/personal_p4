package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.Date;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "quota_company_idx", columnList = "companyId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class Quotation extends PersistableEntity<Long> {
    @Id
    private Long id;
    private String code;
    //Nhà cung cấp
    private String supplier;
    private String currency;
    private Double exchangeRate;
    //Hiệu lực
    private Date expiredDate;
    //Thời gian giao hàng
    private Integer leadTime;
    //điều khoản thanh toán
    private Long paymentTerms;
    private String description;


}
