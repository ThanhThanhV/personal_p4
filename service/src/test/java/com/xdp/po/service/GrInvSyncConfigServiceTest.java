package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrInvSyncConfigDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.request.GrInvSyncConfigRequest;
import com.xdp.po.dto.request.GrInvSyncModeRequest;
import com.xdp.po.model.GrInvSyncConfig;
import com.xdp.po.repository.GrInvSyncConfigRepo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.xdp.po.utils.ApplicationConstants.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrInvSyncConfigServiceTest {
    private final RequestContext context = RequestContext.of(137L, "test");
    private final Instant requestTime = context.getRequestTime().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    private final Instant start = Instant.parse("2026-10-01T00:00:00Z");
    private final Instant end = Instant.parse("2026-11-01T00:00:00Z");
    private final GrInvSyncConfigRepo repo = mock(GrInvSyncConfigRepo.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query lock = mock(Query.class);
    private final GrInvSyncConfigService service = new GrInvSyncConfigService(repo, entityManager);

    @BeforeEach
    void setup() {
        when(entityManager.createNativeQuery(anyString())).thenReturn(lock);
        when(lock.setParameter("cid", 137L)).thenReturn(lock);
        when(repo.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void khongCauHinhThiAutoVaLayThoiDiemRequestDungTenant() {
        when(repo.effective(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 2))).thenReturn(List.of());
        GrInvSyncModeDTO mode = service.effective(context, null);
        assertThat(mode.syncAuto()).isTrue();
        assertThat(mode.configId()).isNull();
        assertThat(mode.at()).isEqualTo(requestTime);
        verify(repo).effective(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 2));
    }

    @Test
    void cauHinhThuCongTheoMocTraCuuKhongDungClockHayCompanyKhac() {
        GrInvSyncConfig config = config(false);
        when(repo.effective(137L, ENTITY_ACTIVE, start, PageRequest.of(0, 2))).thenReturn(List.of(config));
        GrInvSyncModeDTO mode = service.effective(context, start);
        assertThat(mode.syncAuto()).isFalse();
        assertThat(mode.configId()).isEqualTo(config.getId());
        assertThat(mode.at()).isEqualTo(start);
    }

    @Test
    void duLieuTrungHieuLucKhongChonNgamMotDong() {
        when(repo.effective(137L, ENTITY_ACTIVE, start, PageRequest.of(0, 2)))
                .thenReturn(List.of(config(true), config(false)));
        assertThatThrownBy(() -> service.effective(context, start)).isInstanceOf(BusinessException.class);
    }

    @Test
    void taoKhoaCompanyTruocCheckOverlapVaGanCompanyTuContext() {
        GrInvSyncConfigRequest request = request(false);
        GrInvSyncConfigDTO created = service.create(context, request);
        assertThat(created.syncAuto()).isFalse();
        assertThat(created.status()).isEqualTo(ENTITY_ACTIVE);
        InOrder ordered = inOrder(lock, repo);
        ordered.verify(lock).getSingleResult();
        ordered.verify(repo).overlaps(137L, ENTITY_ACTIVE, -1L, start, end);
        ArgumentCaptor<GrInvSyncConfig> capture = org.mockito.ArgumentCaptor.forClass(GrInvSyncConfig.class);
        ordered.verify(repo).save(capture.capture());
        assertThat(capture.getValue().getCompanyId()).isEqualTo(137L);
    }

    @Test
    void khoangMoKhongGioiHanVanCheckOverlap() {
        GrInvSyncConfigRequest request = request(false);
        request.setEffectiveTo(null);
        service.create(context, request);
        verify(repo).overlaps(137L, ENTITY_ACTIVE, -1L, start, null);
    }

    @Test
    void trungKhoangKhongLuu() {
        when(repo.overlaps(137L, ENTITY_ACTIVE, -1L, start, end)).thenReturn(true);
        assertThatThrownBy(() -> service.create(context, request(false))).isInstanceOf(BusinessException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void khoangBangNhauHoacNguocVaThieuModeBiChanTruocKhoa() {
        GrInvSyncConfigRequest request = request(false);
        for (Instant invalidEnd : List.of(start, start.minusSeconds(1))) {
            request.setEffectiveTo(invalidEnd);
            assertThatThrownBy(() -> service.create(context, request)).isInstanceOf(BusinessException.class);
        }
        request.setEffectiveTo(end);
        request.setSyncAuto(null);
        assertThatThrownBy(() -> service.create(context, request)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(entityManager);
        verify(repo, never()).save(any());
    }

    @Test
    void statusSaiBiChanTaiServiceDuCallerKhongQuaController() {
        GrInvSyncConfigRequest request = request(true);
        request.setStatus(7);
        assertThatThrownBy(() -> service.create(context, request)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(entityManager);
    }

    @Test
    void suaLoaiChinhDongRaKhoiOverlap() {
        when(repo.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(config(true)));
        GrInvSyncConfigDTO result = service.update(context, 10L, request(false));
        assertThat(result.syncAuto()).isFalse();
        verify(repo).overlaps(137L, ENTITY_ACTIVE, 10L, start, end);
    }

    @Test
    void suaHoacNgungCauHinhCompanyKhacBiChan() {
        when(repo.findByCompanyIdAndId(137L, 99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(context, 99L, request(false))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.disable(context, 99L)).isInstanceOf(BusinessException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void inactiveKhongCanKiemTraTrungVaKhongXoaLichSu() {
        GrInvSyncConfigRequest request = request(false);
        request.setStatus(ENTITY_INACTIVE);
        service.create(context, request);
        verify(repo, never()).overlaps(anyLong(), anyInt(), anyLong(), any(), any());
        GrInvSyncConfig config = config(false);
        when(repo.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(config));
        service.disable(context, 10L);
        assertThat(config.getStatus()).isEqualTo(ENTITY_INACTIVE);
        assertThat(config.getSyncAuto()).isFalse();
        verify(repo, never()).delete(any());
    }

    @Test
    void danhSachCoTenantVaGioiHanPhanTrang() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(repo.findByCompanyIdOrderByEffectiveFromDescIdDesc(137L, pageable))
                .thenReturn(new PageImpl<>(List.of(config(false))));
        assertThat(service.list(context, pageable).getContent()).singleElement()
                .satisfies(row -> assertThat(row.syncAuto()).isFalse());
        assertThatThrownBy(() -> service.list(context, PageRequest.of(0, 201))).isInstanceOf(BusinessException.class);
    }

    @Test
    void chuyenModeLanDauChiCanBooleanTuSinhThoiGianVaVoHan() {
        GrInvSyncConfigDTO result = service.mode(context, mode(false));
        assertThat(result.syncAuto()).isFalse();
        assertThat(result.effectiveFrom()).isEqualTo(requestTime);
        assertThat(result.effectiveTo()).isNull();
        assertThat(result.effective()).isTrue();
        assertThat(result.description()).isEqualTo("Kho thu cong");
        assertThat(new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules()
                .valueToTree(result).path("updateBy").asText()).isEqualTo("test");
        verify(repo).overlaps(137L, ENTITY_ACTIVE, -1L, requestTime, null);
    }

    @Test
    void doiModeKhepDongCuVaGiuModeMoTaLichSu() {
        GrInvSyncConfig old = config(true);
        old.setEffectiveFrom(requestTime.minusSeconds(60));
        old.setEffectiveTo(null);
        old.setDescription("Auto cu");
        when(repo.effective(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 2)))
                .thenReturn(List.of(old));
        GrInvSyncConfigDTO result = service.mode(context, mode(false));
        assertThat(old.getEffectiveTo()).isEqualTo(requestTime);
        assertThat(old.getSyncAuto()).isTrue();
        assertThat(old.getDescription()).isEqualTo("Auto cu");
        assertThat(old.toDTO(requestTime).effective()).isFalse();
        assertThat(result.effective()).isTrue();
        InOrder order = inOrder(lock, repo);
        order.verify(lock).getSingleResult();
        order.verify(repo).effective(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 2));
        order.verify(repo).saveAndFlush(old);
        order.verify(repo).next(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 1));
    }

    @Test
    void doiModeGiuLichTuongLaiKhongDeKhoangMoiChongLen() {
        GrInvSyncConfig future = config(true);
        future.setEffectiveFrom(requestTime.plusSeconds(3600));
        when(repo.next(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 1)))
                .thenReturn(List.of(future));
        GrInvSyncConfigDTO result = service.mode(context, mode(false));
        assertThat(result.effectiveTo()).isEqualTo(future.getEffectiveFrom());
        verify(repo).overlaps(137L, ENTITY_ACTIVE, -1L, requestTime, future.getEffectiveFrom());
    }

    @Test
    void goiLapModeVaDoiCungMocKhongSinhDongTrungHayKhoangRong() {
        GrInvSyncConfig current = config(false);
        current.setEffectiveFrom(requestTime);
        current.setEffectiveTo(null);
        when(repo.effective(137L, ENTITY_ACTIVE, requestTime, PageRequest.of(0, 2)))
                .thenReturn(List.of(current));
        assertThat(service.mode(context, mode(false)).id()).isEqualTo(current.getId());
        GrInvSyncModeRequest auto = mode(true);
        auto.setDescription(null);
        GrInvSyncConfigDTO result = service.mode(context, auto);
        assertThat(result.id()).isEqualTo(current.getId());
        assertThat(result.syncAuto()).isTrue();
        assertThat(result.effectiveTo()).isNull();
        verify(repo, never()).saveAndFlush(any());
        verify(repo, never()).next(any(), any(), any(), any());
    }

    @Test
    void danhSachCoLichCuHienTaiTuongLaiInactiveVaMoTa() {
        Instant now = requestTime;
        GrInvSyncConfig old = config(true);
        old.setEffectiveFrom(now.minusSeconds(120));
        old.setEffectiveTo(now);
        old.setDescription("Auto cu");
        GrInvSyncConfig current = config(false);
        current.setEffectiveFrom(now);
        current.setEffectiveTo(null);
        current.setDescription("Kho thu cong");
        GrInvSyncConfig future = config(true);
        future.setEffectiveFrom(now.plusSeconds(120));
        future.setEffectiveTo(null);
        GrInvSyncConfig inactive = config(true);
        inactive.setEffectiveFrom(now.minusSeconds(1));
        inactive.setEffectiveTo(null);
        inactive.setStatus(ENTITY_INACTIVE);
        when(repo.findByCompanyIdOrderByEffectiveFromDescIdDesc(137L, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(future, current, old, inactive)));
        List<GrInvSyncConfigDTO> rows = service.list(context, PageRequest.of(0, 20)).getContent();
        assertThat(rows).extracting(row -> row.effective()).containsExactly(false, true, false, false);
        assertThat(rows).extracting(row -> row.description()).contains("Auto cu", "Kho thu cong");
        assertThat(rows.get(1).effectiveTo()).isNull();
    }

    @Test
    void suaLichCuDuocPhepVaKhoangMoVanDuocCapNhat() {
        GrInvSyncConfig old = config(true);
        old.setEffectiveFrom(start.minusSeconds(120));
        old.setEffectiveTo(start);
        when(repo.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(old));
        GrInvSyncConfigRequest request = request(false);
        request.setEffectiveTo(null);
        request.setDescription("Cap nhat lai lich");
        GrInvSyncConfigDTO result = service.update(context, 10L, request);
        assertThat(result.effectiveTo()).isNull();
        assertThat(result.description()).isEqualTo("Cap nhat lai lich");
        verify(repo).overlaps(137L, ENTITY_ACTIVE, 10L, start, null);
    }

    @Test
    void modeThieuBooleanHoacMoTaQuaDaiBiChanTruocKhoa() {
        GrInvSyncModeRequest request = mode(false);
        request.setSyncAuto(null);
        assertThatThrownBy(() -> service.mode(context, request)).isInstanceOf(BusinessException.class);
        request.setSyncAuto(false);
        request.setDescription("x".repeat(501));
        assertThatThrownBy(() -> service.mode(context, request)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(entityManager);
    }

    private GrInvSyncModeRequest mode(boolean auto) {
        GrInvSyncModeRequest request = new GrInvSyncModeRequest();
        request.setSyncAuto(auto);
        request.setDescription("Kho thu cong");
        return request;
    }

    private GrInvSyncConfig config(boolean auto) {
        GrInvSyncConfig config = GrInvSyncConfig.of(context, request(auto));
        config.setId(10L);
        return config;
    }

    private GrInvSyncConfigRequest request(boolean auto) {
        GrInvSyncConfigRequest request = new GrInvSyncConfigRequest();
        request.setSyncAuto(auto);
        request.setEffectiveFrom(start);
        request.setEffectiveTo(end);
        return request;
    }
}
