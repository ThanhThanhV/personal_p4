package com.xdp.po.dto;

import com.xdp.po.model.LogSyncData;

public record LogSyncDataRecord<H>(H result, LogSyncData logSyncData) {

}
