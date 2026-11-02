package com.xdp.po.handler.notice;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.lib.dto.RequestContext;
import com.xdp.notice.share.NoticeConfigShare;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.service.LogSyncDataService;
import com.xdp.po.service.NoticeFailureLogService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.user.share.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NoticeFactoryTest {

    private static final RequestContext CONTEXT = RequestContext.of(137L, "approver");
    private EmailHandler email;
    private NoticeHandler web;
    private NoticeConfigShare config;
    private UserService users;
    private LogSyncDataService logs;
    private NoticeFactory factory;
    private NoticeRequest request;

    @BeforeEach
    void setUp() throws Exception {
        email = spy(new EmailHandler());
        web = mock(NoticeHandler.class);
        config = mock(NoticeConfigShare.class);
        users = mock(UserService.class);
        logs = mock(LogSyncDataService.class);
        when(web.getChannel()).thenReturn("web");
        doReturn(config).when(email).getConfigApi();
        doReturn(users).when(email).getUserService();
        doNothing().when(email).publishNotice(any(), anyString(), anyList());
        ReflectionTestUtils.setField(email, "noticeTopic", "notice-test");
        when(config.getTemplate(anyString(), eq(137L), eq("close"), eq("scm-po-service")))
                .thenReturn(Map.of("vi.email", Map.of("title", "Approved PR", "content", "PR approved")));
        when(users.getLocaleUsers(137L, "approver", Set.of("creator")))
                .thenReturn(Map.of("vi", Map.of("creator", Map.of("fullName", "Creator"))));
        factory = new NoticeFactory(List.of(email, web), new NoticeFailureLogService(logs));
        request = NoticeRequest.build("pr_header", "WF_TASK", "close",
                Map.of("code", "PR-101", "root_id", 101L), Set.of("creator"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"template", "locale", "publish"})
    void errorsInEmailPipelineAreRecordedAndWebStillRuns(String stage) throws Exception {
        NullPointerException failure = new NullPointerException(stage + " is null");
        switch (stage) {
            case "template" -> when(config.getTemplate(anyString(), eq(137L), eq("close"), eq("scm-po-service")))
                    .thenThrow(failure);
            case "locale" -> when(users.getLocaleUsers(137L, "approver", Set.of("creator")))
                    .thenThrow(failure);
            case "publish" -> doThrow(failure).when(email).publishNotice(eq(CONTEXT), eq("notice-test"), anyList());
            default -> throw new AssertionError(stage);
        }

        assertThatCode(() -> factory.send(CONTEXT, request, new LinkedHashSet<>(List.of("email", "web"))))
                .doesNotThrowAnyException();

        verify(web).send(CONTEXT, request);
        ArgumentCaptor<LogSyncData> captured = ArgumentCaptor.forClass(LogSyncData.class);
        verify(logs).saveLog(captured.capture());
        LogSyncData entry = captured.getValue();
        assertThat(entry.getCompanyId()).isEqualTo(137L);
        assertThat(entry.getCode()).isEqualTo("PR-101");
        assertThat(entry.getType()).isEqualTo("PR");
        assertThat(entry.getState()).isEqualTo("ERROR");
        assertThat(entry.getStatus()).isEqualTo(ApplicationConstants.ENTITY_INACTIVE);
        assertThat(entry.getMessageError()).contains("NullPointerException", stage + " is null");
        assertThat(entry.getStackTrace()).contains("NoticeFactoryTest");
        assertThat(entry.getMethod()).contains("channel=email", "action=close", "rootId=101");
        assertThat(entry.getEndDate()).isAfterOrEqualTo(entry.getStartDate());
        assertThat(entry.getTimeSync()).isGreaterThanOrEqualTo(0);
        assertThat(entry.getCreateBy()).isEqualTo("approver");
    }

    @Test
    void successfulEmailPublishesExpectedRecipientsAndDoesNotCreateErrorLog() {
        factory.send(CONTEXT, request, Set.of("email", "web"));

        ArgumentCaptor<List<EventRequest<Map<String, Object>>>> events = ArgumentCaptor.forClass(List.class);
        verify(email).publishNotice(eq(CONTEXT), eq("notice-test"), events.capture());
        assertThat(events.getValue()).hasSize(1);
        assertThat(events.getValue().getFirst().getEvent()).isEqualTo("email");
        assertThat(events.getValue().getFirst().getPayload())
                .containsEntry("to", Set.of("creator"))
                .containsEntry("subject", "Approved PR");
        verify(web).send(CONTEXT, request);
        verifyNoInteractions(logs);
    }

    @Test
    void missingOptionalTemplateStillSkipsEmailWithoutError() {
        when(config.getTemplate(anyString(), eq(137L), eq("close"), eq("scm-po-service")))
                .thenReturn(Map.of());

        factory.send(CONTEXT, request, Set.of("email", "web"));

        verify(email, never()).publishNotice(any(), anyString(), anyList());
        verify(web).send(CONTEXT, request);
        verifyNoInteractions(logs);
    }
}
