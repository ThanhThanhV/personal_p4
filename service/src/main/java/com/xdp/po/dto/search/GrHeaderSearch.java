package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrHeaderSearch extends BasicSearch {

    @Builder.Default
    Set<String> poHeaderCodes = Set.of("#");

    @Builder.Default
    Set<String> grHeaderCodes = Set.of("#");

    @Builder.Default
    Set<String> ignoreTransTypes = Set.of("#");

    @Builder.Default
    String supplier = "#";

    @Builder.Default
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date fromDocumentDate = new Date(0);

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date toDocumentDate;

    public void setPoHeaderCodes(Set<String> poHeaderCodes) {
        this.poHeaderCodes = poHeaderCodes == null ? Set.of("#") : poHeaderCodes;
    }

    public void setGrHeaderCodes(Set<String> grHeaderCodes) {
        this.grHeaderCodes = grHeaderCodes == null ? Set.of("#") : grHeaderCodes;
    }

    public void setSetIgnoreTransTypes(Set<String> ignoreTransTypes) {
        this.ignoreTransTypes = ignoreTransTypes == null ? Set.of("#") : ignoreTransTypes;
    }

    public void setSupplier(String supplier) {
        this.supplier = supplier == null ? "#" : supplier;
    }

}
