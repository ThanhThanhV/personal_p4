package com.xdp.po.service;

import com.xdp.po.integration.PurchasingIdentityResolver;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.handler.notice.NoticeFactory;
import com.xdp.po.handler.notice.NoticeHandler;
import com.xdp.po.handler.notice.NoticeRequest;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.WorkflowTxService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PrHeaderFinishRequestTest {

    private static final RequestContext CONTEXT = RequestContext.of(137L, "approver");
    private static final WorkflowRequest REQUEST = WorkflowRequest.builder().rootId(101L).build();
    private JdbcTemplate jdbc;
    private DataSourceTransactionManager transactionManager;
    private PrHeaderRepo headerRepo;
    private PrTransactionRepo transactionRepo;
    private LogSyncDataRepo logRepo;
    private WorkflowApi workflowApi;
    private SupportService supportService;
    private NoticeFactory notices;
    private NoticeFailureLogService failureLogger;
    private PrHeaderService target;
    private PrHeaderService service;
    private PrHeader header;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource source = new DriverManagerDataSource(
                "jdbc:h2:mem:pr_notice_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(source);
        transactionManager = new DataSourceTransactionManager(source);
        jdbc.execute("CREATE TABLE approval_header (id BIGINT PRIMARY KEY, status INT)");
        jdbc.execute("CREATE TABLE approval_detail (header_id BIGINT PRIMARY KEY, status INT)");
        jdbc.execute("CREATE TABLE notice_log (code VARCHAR(30), type VARCHAR(15), state VARCHAR(20), "
                + "message_error CLOB, stack_trace CLOB, method VARCHAR(255))");
        jdbc.update("INSERT INTO approval_header VALUES (101, ?)", ApplicationConstants.STATUS_PENDING);
        jdbc.update("INSERT INTO approval_detail VALUES (101, ?)", ApplicationConstants.STATUS_PENDING);

        headerRepo = mock(PrHeaderRepo.class);
        transactionRepo = mock(PrTransactionRepo.class);
        logRepo = mock(LogSyncDataRepo.class);
        workflowApi = mock(WorkflowApi.class);
        supportService = mock(SupportService.class);
        notices = mock(NoticeFactory.class);
        LogSyncDataService logService = transactional(new LogSyncDataService(logRepo, new ObjectMapper()));
        failureLogger = new NoticeFailureLogService(logService);
        header = PrHeader.builder().id(101L).companyId(137L).code("PR-101").type("PR")
                .status(ApplicationConstants.STATUS_PENDING).createBy("creator")
                .requestDate(Instant.now()).totalAmount(BigDecimal.TEN).build();
        when(headerRepo.findByCompanyIdAndId(137L, 101L)).thenReturn(Optional.of(header));
        when(headerRepo.save(any(PrHeader.class))).thenAnswer(invocation -> {
            PrHeader saved = invocation.getArgument(0);
            jdbc.update("UPDATE approval_header SET status=? WHERE id=?", saved.getStatus(), saved.getId());
            return saved;
        });
        doAnswer(invocation -> jdbc.update("UPDATE approval_detail SET status=? WHERE header_id=?",
                invocation.getArgument(2, Integer.class), invocation.getArgument(1, Long.class)))
                .when(transactionRepo).updateStatus(anyLong(), anyLong(), anyInt());
        when(logRepo.save(any(LogSyncData.class))).thenAnswer(invocation -> {
            LogSyncData entry = invocation.getArgument(0);
            jdbc.update("INSERT INTO notice_log VALUES (?, ?, ?, ?, ?, ?)", entry.getCode(), entry.getType(),
                    entry.getState(), entry.getMessageError(), entry.getStackTrace(), entry.getMethod());
            return entry;
        });
        target = spy(new PrHeaderService(mock(PurchasingIdentityResolver.class), headerRepo, transactionRepo, mock(PoTransactionRepo.class),
                supportService, mock(EntityReferenceResolver.class), mock(WorkflowService.class),
                mock(WorkflowTxService.class), workflowApi, mock(UserService.class), failureLogger));
        doReturn(mock(FmHandlerRegistry.class)).when(target).getFmHandlerRegistry();
        doReturn(notices).when(target).getNoticeFactory();
        service = transactional(target);
    }

    @AfterEach
    void tearDown() {
        jdbc.execute("SHUTDOWN");
    }

    @Test
    void successfulNoticeRunsOnlyAfterHeaderAndDetailAreCommitted() {
        doAnswer(invocation -> {
            // Ket noi khac phai doc duoc ca header/detail da commit truoc khi gui mail.
            JdbcTemplate observer = new JdbcTemplate(new DriverManagerDataSource(
                    ((DriverManagerDataSource) jdbc.getDataSource()).getUrl(), "sa", ""));
            assertThat(observer.queryForObject("SELECT status FROM approval_header", Integer.class))
                    .isEqualTo(ApplicationConstants.STATUS_APPROVED);
            assertThat(observer.queryForObject("SELECT status FROM approval_detail", Integer.class))
                    .isEqualTo(ApplicationConstants.STATUS_APPROVED);
            return null;
        }).when(notices).send(eq(CONTEXT), any(NoticeRequest.class), anySet());

        service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST);

        verify(notices).send(eq(CONTEXT), any(NoticeRequest.class), anySet());
        assertApproved();
        assertThat(logCount()).isZero();
    }

    @Test
    void emailNullPointerIsLoggedWhileApprovalAndWebNoticeSucceed() {
        NoticeHandler email = mock(NoticeHandler.class);
        NoticeHandler web = mock(NoticeHandler.class);
        when(email.getChannel()).thenReturn("email");
        when(web.getChannel()).thenReturn("web");
        doThrow(new NullPointerException("mail recipient is null"))
                .when(email).send(eq(CONTEXT), any(NoticeRequest.class));
        doReturn(new NoticeFactory(List.of(email, web), failureLogger)).when(target).getNoticeFactory();

        assertThatCode(() -> service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST))
                .doesNotThrowAnyException();

        assertApproved();
        verify(web).send(eq(CONTEXT), any(NoticeRequest.class));
        assertThat(logCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT code FROM notice_log", String.class)).isEqualTo("PR-101");
        assertThat(jdbc.queryForObject("SELECT type FROM notice_log", String.class)).isEqualTo("PR");
        assertThat(jdbc.queryForObject("SELECT state FROM notice_log", String.class)).isEqualTo("ERROR");
        assertThat(jdbc.queryForObject("SELECT message_error FROM notice_log", String.class))
                .contains("NullPointerException", "mail recipient is null");
        assertThat(jdbc.queryForObject("SELECT stack_trace FROM notice_log", String.class))
                .contains("NullPointerException", "PrHeaderFinishRequestTest");
        assertThat(jdbc.queryForObject("SELECT method FROM notice_log", String.class))
                .contains("channel=email", "rootId=101");
    }

    @Test
    void noticePreparationFailureDoesNotUndoApprovalAndIsLogged() {
        doThrow(new NullPointerException("workflow history is null"))
                .when(workflowApi).getHistoryByApp(eq(CONTEXT), eq(101L), anyString(), eq("PR"));

        assertThatCode(() -> service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST))
                .doesNotThrowAnyException();

        assertApproved();
        verifyNoInteractions(notices);
        assertThat(logCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT method FROM notice_log", String.class))
                .contains("PrHeaderService.finishRequest", "rootId=101");
    }

    @Test
    void logDatabaseFailureDoesNotUndoApprovalOrThrowFromAfterCommit() {
        doThrow(new IllegalStateException("mail unavailable"))
                .when(notices).send(eq(CONTEXT), any(NoticeRequest.class), anySet());
        doThrow(new IllegalStateException("log database unavailable")).when(logRepo).save(any(LogSyncData.class));

        assertThatCode(() -> service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST))
                .doesNotThrowAnyException();

        assertApproved();
        assertThat(logCount()).isZero();
    }

    @Test
    void outerTransactionRollbackDoesNotSendNotice() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST);
            verifyNoInteractions(notices);
            status.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("SELECT status FROM approval_header", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_PENDING);
        assertThat(jdbc.queryForObject("SELECT status FROM approval_detail", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_PENDING);
        verifyNoInteractions(notices);
        assertThat(logCount()).isZero();
    }

    @Test
    void detailUpdateFailureStillRollsBackApproval() {
        doThrow(new IllegalStateException("detail update failed"))
                .when(transactionRepo).updateStatus(137L, 101L, ApplicationConstants.STATUS_APPROVED);

        assertThatThrownBy(() -> service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST))
                .isInstanceOf(BusinessException.class);

        assertThat(jdbc.queryForObject("SELECT status FROM approval_header", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_PENDING);
        verifyNoInteractions(notices);
    }

    @Test
    void closedPeriodStillBlocksApprovalAndDoesNotSendNotice() {
        doThrow(new BusinessException("period is closed")).when(supportService)
                .checkIsOpenPeriod(CONTEXT, ApplicationConstants.MODULE_ID.PO, header.getRequestDate());

        assertThatThrownBy(() -> service.finishRequest(CONTEXT, ApplicationConstants.STATUS_APPROVED, REQUEST))
                .isInstanceOf(BusinessException.class);

        assertThat(jdbc.queryForObject("SELECT status FROM approval_header", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_PENDING);
        verify(headerRepo, never()).save(any());
        verifyNoInteractions(notices);
    }

    @Test
    void failureLogUsesIndependentTransactionAndSurvivesCallerRollback() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            failureLogger.logFailure(CONTEXT, "PR-101", "PR", "email", new NullPointerException());
            status.setRollbackOnly();
        });

        assertThat(logCount()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT message_error FROM notice_log", String.class))
                .isEqualTo("java.lang.NullPointerException");
        assertThat(TransactionSynchronizationManager.isSynchronizationActive()).isFalse();
    }

    private <T> T transactional(T bean) {
        ProxyFactory proxy = new ProxyFactory(bean);
        proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(transactionManager, new AnnotationTransactionAttributeSource()));
        return (T) proxy.getProxy();
    }

    private void assertApproved() {
        assertThat(jdbc.queryForObject("SELECT status FROM approval_header", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_APPROVED);
        assertThat(jdbc.queryForObject("SELECT status FROM approval_detail", Integer.class))
                .isEqualTo(ApplicationConstants.STATUS_APPROVED);
    }

    private int logCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notice_log", Integer.class);
    }
}
