package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.model.GrHeader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GrSyncAutoDefaultTest {
    @Test
    void macDinhTrueChoDtoBuilderJsonVaEntity() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        RequestContext context = RequestContext.of(137L, "test");
        assertThat(new GrHeaderDTO().getSyncAuto()).isTrue();
        assertThat(GrHeaderDTO.builder().build().getSyncAuto()).isTrue();
        assertThat(mapper.readValue("{}", GrHeaderDTO.class).getSyncAuto()).isTrue();
        assertThat(GrHeader.of(context, GrHeaderDTO.builder().syncAuto(null).build()).getSyncAuto()).isTrue();
        assertThat(GrHeader.builder().build().getSyncAuto()).isTrue();
        assertThat(new com.xdp.scm_po.sdk.dto.GrHeaderDTO().getSyncAuto()).isTrue();
        assertThat(com.xdp.scm_po.sdk.dto.GrHeaderDTO.builder().build().getSyncAuto()).isTrue();
        assertThat(mapper.readValue("{}", com.xdp.scm_po.sdk.dto.GrHeaderDTO.class).getSyncAuto()).isTrue();
    }

    @Test
    void chiChonFalseMoiTaoCoCheThuCong() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        GrHeaderDTO dto = mapper.readValue("{\"syncAuto\":false}", GrHeaderDTO.class);
        assertThat(dto.getSyncAuto()).isFalse();
        assertThat(GrHeader.of(RequestContext.of(137L, "test"), dto).getSyncAuto()).isFalse();
        assertThat(mapper.readValue("{\"syncAuto\":false}", com.xdp.scm_po.sdk.dto.GrHeaderDTO.class)
                .getSyncAuto()).isFalse();
    }
}
