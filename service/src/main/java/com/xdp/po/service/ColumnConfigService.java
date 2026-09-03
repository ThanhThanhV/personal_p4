package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.ColumnConfigDTO;
import com.xdp.po.dto.ColumnConfigDetailDTO;
import com.xdp.po.model.ColumnConfig;
import com.xdp.po.model.ColumnConfigDetail;
import com.xdp.po.repository.ColumnConfigDetailRepo;
import com.xdp.po.repository.ColumnConfigRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ColumnConfigService {

    final ColumnConfigRepo columnConfigRepo;

    final ColumnConfigDetailRepo columnConfigDetailRepo;

    @Transactional(readOnly = true)
    public ColumnConfigDTO findByCompanyIdAndId(Long cid, Long id) {
        ColumnConfig config = columnConfigRepo
                .findByCompanyIdAndIdAndStatus(cid, id, ApplicationConstants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.column_config_not_found));
        return ColumnConfigDTO.of(config, readDetails(cid, config.getId(), false));
    }

    /**
     * Chưa có cấu hình thì trả DTO rỗng chứ không lỗi: người dùng lần đầu vào màn hình là chuyện
     * bình thường, FE sẽ tự dùng thứ tự cột mặc định.
     */
    @Transactional(readOnly = true)
    public ColumnConfigDTO findByCompanyIdAndUserIdAndObjectTypeId(Long cid, String uid, Integer objectTypeId,
                                                                   boolean includeHidden) {
        return columnConfigRepo
                .findByCompanyIdAndUserIdAndObjectTypeIdAndStatus(cid, uid, objectTypeId, ApplicationConstants.ENTITY_ACTIVE)
                .map(config -> ColumnConfigDTO.of(config, readDetails(cid, config.getId(), includeHidden)))
                .orElseGet(() -> ColumnConfigDTO.of(null, List.of()));
    }

    @Transactional
    public ColumnConfigDTO create(RequestContext context, ColumnConfigDTO request) {
        Long cid = context.getCompanyId();
        String userId = resolveUserId(context, request);

        ColumnConfig config = columnConfigRepo.save(
                ColumnConfig.of(context, request.getObjectTypeId(), userId));

        List<ColumnConfigDetailDTO> details = new ArrayList<>();
        for (ColumnConfigDetailDTO dto : safeDetails(request)) {
            ColumnConfigDetail entity = ColumnConfigDetail.of(context, config.getId(), dto.getColumnName(),
                    dto.getColumnWidth(), dto.getColumnOrder(), dto.getStatus());
            details.add(ColumnConfigDetailDTO.of(columnConfigDetailRepo.save(entity)));
        }

        log.info("column_config create companyId={} userId={} objectTypeId={} columns={}",
                cid, userId, request.getObjectTypeId(), details.size());
        return ColumnConfigDTO.of(config, details);
    }

    @Transactional
    public ColumnConfigDTO update(RequestContext context, Long id, ColumnConfigDTO request) {
        Long cid = context.getCompanyId();

        // Không tìm thấy thì báo lỗi thật. Bản CRM dùng orElse(new ColumnConfig()) rồi vẫn ghi detail
        // với columnConfigId = null - dữ liệu mất im lặng và FE không có cách nào biết.
        ColumnConfig config = columnConfigRepo
                .findByCompanyIdAndIdAndStatus(cid, id, ApplicationConstants.ENTITY_ACTIVE)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.column_config_not_found));

        List<ColumnConfigDetailDTO> requestDetails = safeDetails(request);
        if (requestDetails.isEmpty()) {
            return ColumnConfigDTO.of(config, readDetails(cid, config.getId(), true));
        }

        // Lấy toàn bộ dòng (cả đang ẩn) và gom theo columnName để tái sử dụng đúng dòng cũ.
        // FE debounce-lưu liên tục khi kéo-thả, nếu insert dòng mới mỗi lần lưu thì bảng phình vô hạn.
        // Nếu dữ liệu cũ lỡ trùng columnName, giữ dòng gặp đầu tiên.
        List<ColumnConfigDetail> existingList =
                columnConfigDetailRepo.findAllByCompanyIdAndColumnConfigIdOrderByColumnOrderAsc(cid, config.getId());
        Map<String, ColumnConfigDetail> existingByName = existingList.stream()
                .collect(Collectors.toMap(ColumnConfigDetail::getColumnName, d -> d, (a, b) -> a, LinkedHashMap::new));

        Set<String> incomingNames = requestDetails.stream()
                .map(ColumnConfigDetailDTO::getColumnName)
                .collect(Collectors.toSet());

        List<ColumnConfigDetailDTO> results = new ArrayList<>();
        for (ColumnConfigDetailDTO dto : requestDetails) {
            ColumnConfigDetail entity = existingByName.get(dto.getColumnName());
            if (entity == null) {
                entity = ColumnConfigDetail.of(context, config.getId(), dto.getColumnName(),
                        dto.getColumnWidth(), dto.getColumnOrder(), dto.getStatus());
            } else {
                entity.update(context, dto.getColumnWidth(), dto.getColumnOrder(), dto.getStatus());
            }
            results.add(ColumnConfigDetailDTO.of(columnConfigDetailRepo.save(entity)));
        }

        // Dòng đang hiện nhưng không còn trong payload => cột vừa bị ẩn. Chuyển INACTIVE, không xoá cứng,
        // để lần sau bật lại thì cột về đúng vị trí cũ.
        for (ColumnConfigDetail existing : existingList) {
            if (ApplicationConstants.ENTITY_ACTIVE.equals(existing.getStatus())
                    && !incomingNames.contains(existing.getColumnName())) {
                existing.update(context, existing.getColumnWidth(), existing.getColumnOrder(),
                        ApplicationConstants.ENTITY_INACTIVE);
                columnConfigDetailRepo.save(existing);
            }
        }

        config.touch(context);
        columnConfigRepo.save(config);

        results.sort(Comparator.comparing(ColumnConfigDetailDTO::getColumnOrder,
                Comparator.nullsLast(Comparator.naturalOrder())));

        log.info("column_config update companyId={} id={} columns={}", cid, config.getId(), results.size());
        return ColumnConfigDTO.of(config, results);
    }

    private List<ColumnConfigDetailDTO> readDetails(Long cid, Long columnConfigId, boolean includeHidden) {
        List<ColumnConfigDetail> details = includeHidden
                ? columnConfigDetailRepo.findAllByCompanyIdAndColumnConfigIdOrderByColumnOrderAsc(cid, columnConfigId)
                : columnConfigDetailRepo.findAllByCompanyIdAndColumnConfigIdAndStatusOrderByColumnOrderAsc(
                        cid, columnConfigId, ApplicationConstants.ENTITY_ACTIVE);
        return details.stream().map(ColumnConfigDetailDTO::of).toList();
    }

    private List<ColumnConfigDetailDTO> safeDetails(ColumnConfigDTO request) {
        return request.getColumnConfigDetailDTOS() == null ? List.of() : request.getColumnConfigDetailDTOS();
    }

    /**
     * userId lấy từ header uid là chính; chỉ dùng userId trong body khi header không có gì.
     * Không cho phép body ghi đè để một người không tạo được cấu hình đứng tên người khác.
     */
    private String resolveUserId(RequestContext context, ColumnConfigDTO request) {
        return StringUtils.isNotBlank(context.getRequester()) ? context.getRequester() : request.getUserId();
    }
}
