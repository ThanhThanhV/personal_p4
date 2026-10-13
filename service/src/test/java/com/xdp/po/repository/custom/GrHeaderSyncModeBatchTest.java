package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.service.GrInvSyncConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Mock JDBC de kiem tra cot/bind va duong V2/import, khong tao database test moi. */
class GrHeaderSyncModeBatchTest {
    private final RequestContext context = RequestContext.of(137L, "test");
    private final GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);
    private final GrHeaderCustomRepo repo = new GrHeaderCustomRepo(configs);
    private final Connection connection = mock(Connection.class);
    private final PreparedStatement insert = mock(PreparedStatement.class);
    private final PreparedStatement update = mock(PreparedStatement.class);

    @BeforeEach
    void setup() throws Exception {
        ReflectionTestUtils.setField(repo, "dbSchema", "scm_po_test");
        when(connection.prepareStatement(startsWith("INSERT"))).thenReturn(insert);
        when(connection.prepareStatement(startsWith("UPDATE"))).thenReturn(update);
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, context.getRequestTime(), 10L));
    }

    @Test
    void insertV2ImportGhiFalseTuCauHinhVaChiTraMotLanChoBatch() throws Exception {
        GrHeaderDTO first = header(1L, true);
        GrHeaderDTO second = header(2L, true);
        repo.processSaveAll(connection, context, List.of(first, second));
        assertThat(first.getSyncAuto()).isFalse();
        assertThat(second.getSyncAuto()).isFalse();
        verify(configs).effective(context, null);
        verify(insert, times(2)).setObject(33, false);
        String sql = repo.getInsertSql().toString();
        assertThat(sql).contains("receiver, sync_auto");
        assertThat(sql.chars().filter(c -> c == '?').count()).isEqualTo(33);
    }

    @Test
    void suaJdbcGanLaiModeTuCauHinhKhongGhiDeMarkerDaSync() throws Exception {
        GrHeaderDTO existing = header(1L, false);
        existing.setSyncAuto(true);
        existing.setInventorySynced(true);
        repo.processSaveAll(connection, context, List.of(existing));
        verify(configs).effective(context, null);
        assertThat(existing.getSyncAuto()).isFalse();
        assertThat(existing.getInventorySynced()).isTrue();
        String sql = repo.getUpdateSql().toString();
        assertThat(sql).contains("sync_auto = ?").doesNotContain("inventory_synced");
        assertThat(sql.chars().filter(c -> c == '?').count()).isEqualTo(30);
        verify(update).setObject(28, false);
        verify(update).setObject(29, 137L);
        verify(update).setObject(30, 1L);
    }

    @Test
    void cauHinhAutoGhiDePayloadFalseTrenPhieuMoi() throws Exception {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        GrHeaderDTO header = header(1L, true);
        header.setSyncAuto(false);
        repo.processSaveAll(connection, context, List.of(header));
        assertThat(header.getSyncAuto()).isTrue();
        verify(insert).setObject(33, true);
    }

    @Test
    void batchCoTaoVaSuaDungCungMotCauHinh() throws Exception {
        GrHeaderDTO created = header(1L, true);
        GrHeaderDTO updated = header(2L, false);
        repo.processSaveAll(connection, context, List.of(created, updated));
        assertThat(created.getSyncAuto()).isFalse();
        assertThat(updated.getSyncAuto()).isFalse();
        verify(configs).effective(context, null);
        verify(insert).setObject(33, false);
        verify(update).setObject(28, false);
    }

    private GrHeaderDTO header(Long id, boolean isNew) {
        GrHeaderDTO header = GrHeaderDTO.builder().id(id).code("GR-" + id).status(5).build();
        header.setNew(isNew);
        return header;
    }
}
