package com.xdp.po.handler.export;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.List;
import java.util.Map;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Ket qua du lieu
public class ExportResult {

    String application;

    String refType;

    List<Map<String, Object>> infos;

    List<Map<String, Object>> raws;

}
