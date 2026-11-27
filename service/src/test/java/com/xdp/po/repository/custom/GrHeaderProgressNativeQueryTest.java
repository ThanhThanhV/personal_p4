package com.xdp.po.repository.custom;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.GrHeader;
import com.xdp.po.service.GrInvSyncConfigService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.DatabaseMetaData;
import java.sql.ParameterMetaData;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrHeaderProgressNativeQueryTest {
    @Test
    void nativeCasBindsTenantVersionAndPreviousRequestStateWithoutForUpdate() throws Exception {
        RequestContext context = RequestContext.of(137L, "tester");
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn("PostgreSQL");
        when(statement.getConnection()).thenReturn(connection);
        when(statement.getParameterMetaData()).thenReturn(mock(ParameterMetaData.class));
        when(statement.executeUpdate()).thenReturn(0);
        GrHeaderCustomRepo repo = spy(new GrHeaderCustomRepo(mock(GrInvSyncConfigService.class)));
        doReturn(dataSource).when(repo).getDataSource(context);
        ReflectionTestUtils.setField(repo, "dbSchema", "scm_po_test");
        GrHeader header = GrHeader.builder().id(10L).companyId(137L).status(1).code("GR-1")
                .requestStatus("close").inventoryProgress("COMPLETE").inventoryCloseState("CLOSED").build();
        assertEquals(0, repo.updateInventoryProgress(context, header, 7L, "partial"));
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(connection).prepareStatement(sql.capture());
        assertTrue(sql.getValue().contains("scm_po_test.gr_header"));
        assertTrue(sql.getValue().contains("company_id=? AND id=? AND COALESCE(version, 0)=?"));
        assertTrue(sql.getValue().contains("request_status IS NOT DISTINCT FROM ?"));
        assertFalse(sql.getValue().toUpperCase().contains("FOR UPDATE"));
        verify(statement).executeUpdate();
    }
}
