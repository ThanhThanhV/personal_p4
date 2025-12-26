package com.xdp.po.handler.import_data.dto;

import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ImportRequest<H extends XDPBaseDTO> {

    String type; // PR, PO, GR

    List<H> headers;

}
