package com.xdp.po.migrate.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrMigrationWorkflowCancellationTest {
    @Test
    void transactionalWorkflowFailureDoesNotMarkPoTransactionRollbackOnly() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection poConnection = mock(Connection.class);
        Connection workflowConnection = mock(Connection.class);
        when(source.getConnection()).thenReturn(poConnection, workflowConnection);
        when(poConnection.getAutoCommit()).thenReturn(true);
        when(workflowConnection.getAutoCommit()).thenReturn(true);
        DataSourceTransactionManager manager = new DataSourceTransactionManager(source);
        WorkflowService sdk = mock(WorkflowService.class);
        doThrow(new IllegalStateException("workflow failed")).when(sdk)
                .cancelRequest(any(), anyLong(), anyString(), anyString());
        WorkflowService transactionalSdk = proxy(sdk, manager);
        GrMigrationWorkflowCancellation cancellation =
                proxy(new GrMigrationWorkflowCancellation(transactionalSdk), manager);

        new TransactionTemplate(manager).executeWithoutResult(status -> {
            try {
                cancellation.cancel(RequestContext.of(137L, "operator"), 10L);
            } catch (IllegalStateException expected) {
                assertThat(expected).hasMessage("workflow failed");
            }
            assertThat(status.isRollbackOnly()).isFalse();
        });
        verify(workflowConnection).rollback();
        verify(poConnection).commit();
        verify(poConnection, never()).rollback();
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(T target, DataSourceTransactionManager manager) {
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        return (T) factory.getProxy();
    }
}
