package com.xdp.po.handler.notice;

import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Map;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class NoticeRequest {

    String entity;

    String application;

    String type;

    String action;

    Map<String, Object> data;

    Set<String> involves;

    public static NoticeRequest build(
            String entity, String type, String action,
            Map<String, Object> data, Set<String> involves
    ) {
        return NoticeRequest.builder()
                .entity(entity)
                .type(type)
                .application("scm-po-service")
                .action(action)
                .data(data)
                .involves(involves)
                .build();
    }

}
