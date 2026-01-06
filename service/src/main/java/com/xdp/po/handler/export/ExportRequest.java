package com.xdp.po.handler.export;

import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Set;

@Setter
@Getter
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ExportRequest {

    ApplicationConstants.ExportType type;

    String application;

    String refType;

    String refId;

    Set<Long> ids;

}
