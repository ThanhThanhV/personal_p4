package com.xdp.po.handler.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.po.handler.export.reference.ReferenceLoader;
import com.xdp.po.handler.export.reference.ReferenceTask;
import com.xdp.po.service.external.ExecuteMdService;
import com.xdp.po.service.external.ExecuteWorkflowService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.IdCollector;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.po.utils.DateUtils;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import com.xdp.storage.share.dto.*;
import com.xdp.storage.share.external.AttachmentShareApi;
import com.xdp.storage.share.external.AttachmentShareV2Api;
import com.xdp.workflow.sdk.service.WorkflowApi;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Slf4j
public abstract class AbstractExportHandler<
        H extends XDPBaseDTO,
        T extends BaseTransactionDTO
        > implements ExportHandler {

    @Value("${spring.application.name:scm-po-service}")
    protected String application;

    protected final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    protected ReferenceLoader referenceLoader;

    @Autowired
    protected ExecuteMdService executeMdService;

    @Autowired
    protected ExecuteWorkflowService executeWorkflowService;

    @Autowired
    protected AttachmentShareApi attachmentShareApi;

    @Autowired
    protected AttachmentShareV2Api attachmentShareV2Api;

    @Autowired
    protected WorkflowApi workflowApi;

    @Override
    public ExportResult process(RequestContext context, ExportRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getIds())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        // Loai ket xuat
        ApplicationConstants.ExportType exportType = ApplicationConstants.ExportType.fromValue(request.getExportType());

        ExportResult result = ExportResult.builder()
                .application(this.application)
                .refType(getTemplate().getValue())
                .build();

        List<Map<String, Object>> infos = new ArrayList<>();
        List<Map<String, Object>> raws = new ArrayList<>();

        // Lay du lieu File
        AttachmentResponse attachmentResponse = !request.isRaw() ? getAttachment(context, exportType) : new AttachmentResponse();

        // Lay du lieu Headers
        List<H> headers = getHeaders(context, request.getIds());

        // Lay du lieu dung chung
        ExportResponse<H> response = initData(context, headers);

        headers.forEach(header -> {
            List<Map<String, Object>> fillTransactions = new ArrayList<>();
            Map<String, Object> fillHeader = new HashMap<>();

            // Bind Header
            bindInfoHeader(context, fillHeader, header, response);

            // Bind Business Header
            bindInfoBusinessHeader(context, fillHeader, header, response);

            // Bind Business Workflow
            bindInfoBusinessWorkflow(context, fillHeader, getHeaderId(header), getEntityName(), getRootType(), header.getStatus());

            int count = 1;
            for (T transaction : getTransactions(header)) {
                Map<String, Object> fillTransaction = new HashMap<>();
                fillTransaction.put("no", count++);

                // Bind Info transaction
                bindInfoTransaction(context, fillTransaction, header, transaction, response);

                // Bind Info Business Transaction
                bindInfoBusinessTransaction(context, fillTransaction, header, transaction, response);

                // Add du lieu
                fillTransactions.add(fillTransaction);
            }
            fillHeader.put("transactions", fillTransactions);

            // log.info("---> Data Export Header: {}, Payload: {}", header.getCode(), JsonObject.mapFrom(fillHeader));

            if (request.isRaw()) {
                raws.add(fillHeader);
            } else {
                // Clone File
                AttachmentActionResponse attachmentActionResponse = cloneAttachment(context, attachmentResponse, header.getId());

                // Xu ly Fill du lieu
                Map<String, Object> actionResult = actionFillAttachment(context, header.getId(), fillHeader, request.isToPdf(), attachmentActionResponse);
                infos.add(actionResult);
            }
        });

        if (ObjectUtils.isNotEmpty(infos)) {
            result.setInfos(infos);
        }
        if (ObjectUtils.isNotEmpty(raws)) {
            result.setRaws(raws);
        }
        return result;
    }

    public AttachmentResponse getAttachment(RequestContext context, ApplicationConstants.ExportType exportType) {
        Map<String, Object> templateData = executeMdService.getTemplateDataByGroup(context, getTemplate().getValue(), exportType);

        if (ObjectUtils.isEmpty(templateData)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_template);
        }

        String id = String.valueOf(MapUtils.getLong(templateData, "id"));
        String code = MapUtils.getString(templateData, "code");

        List<AttachmentResponse> attachmentResponses = attachmentShareApi.getByRefId(
                context.getCompanyId(), context.getRequester(), "ui-md", code, id
        );

        if (ObjectUtils.isEmpty(attachmentResponses)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_file);
        }

        return attachmentResponses.getFirst();
    }

    public AttachmentActionResponse cloneAttachment(RequestContext context,
                                                    AttachmentResponse attachment,
                                                    Long headerId) {
        CloneAttachmentDTO cloneAttachmentDTO = new CloneAttachmentDTO();
        cloneAttachmentDTO.setSrcAttachment(buildAttachment(attachment));
        cloneAttachmentDTO.setTargetAttachment(buildAttachment(headerId));

        // Lay du lieu Clone
        List<AttachmentActionResponse> attachmentActionResponses = attachmentShareApi
                .clone(context.getCompanyId(), context.getRequester(), cloneAttachmentDTO);

        if (ObjectUtils.isEmpty(attachmentActionResponses)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_file_clone);
        }
        return attachmentActionResponses.getFirst();
    }

    public Map<String, Object> actionFillAttachment(RequestContext context,
                                                    Long headerId,
                                                    Map<String, Object> data,
                                                    boolean toPdf,
                                                    AttachmentActionResponse attachment) {
        ActionRequest actionRequest = MapperUtils.map(attachment, ActionRequest.class);
        actionRequest.setCompanyId(context.getCompanyId());
        actionRequest.setRequester(context.getRequester());

        String locate = Optional.ofNullable(context.getLocale()).orElse("vi");

        Map<String, Object> props = new HashMap<>(data);
        actionRequest.setProps(props);
        actionRequest.setIds(Set.of(attachment.getId()));

        Set<String> actions = new HashSet<>(Set.of(ApplicationConstants.AttachmentAction.fill.name()));
        if (toPdf) {
            actions.addAll(Set.of(
                    ApplicationConstants.AttachmentAction.toPdf.name(),
                    ApplicationConstants.AttachmentAction.topdf.name()
            ));
        }
        actionRequest.setAction(actions);

        // Xu ly Fill file
        List<AttachmentResponse> responses = attachmentShareApi.action(
                context.getCompanyId(), context.getRequester(), locate, actionRequest
        );

        AttachmentResponse response = mapper.convertValue(responses.getFirst(), AttachmentResponse.class);
        if (ObjectUtils.isEmpty(response)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_file_fill);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("refId", headerId);
        result.put("attachmentId", response.getId());
        result.put("fileId", response.getFile().getId());

        return result;
    }

    public AttachmentRequest buildAttachment(AttachmentResponse attachment) {
        return AttachmentRequest.builder()
                .application(attachment.getApplication())
                .refType(attachment.getRefType())
                .refId(attachment.getRefId())
                .build();
    }

    public AttachmentRequest buildAttachment(Long headerId) {
        return AttachmentRequest.builder()
                .application(this.application)
                .refType(getTemplate().getValue())
                .refId(String.valueOf(headerId))
                .build();
    }

    private ExportResponse<H> initData(RequestContext context, List<H> headers) {
        if (ObjectUtils.isEmpty(headers)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        // Gom thong tin Id de tim kiem
        IdCollector idCollector = collectAllIds(headers);

        // log.info("========== ID COLLECTOR RESULT ==========");
        // log.info(idCollector.toString());
        // log.info("=========================================");

        // Query song song du lieu
        ExportResponse<H> response = loadReferences(context, idCollector);

        // Gan du lieu Headers
        response.setHeaders(headers);

        return response;
    }

    private IdCollector collectAllIds(List<H> headers) {
        IdCollector result = new IdCollector();

        for (H header : headers) {
            // HEADER
            if (ObjectUtils.isNotEmpty(getSiteCode(header))) {
                result.addSiteCode(getSiteCode(header));
            }
            if (ObjectUtils.isNotEmpty(header.getCreateBy())) {
                result.addUserId(header.getCreateBy());
            }
            if (ObjectUtils.isNotEmpty(header.getUpdateBy())) {
                result.addUserId(header.getUpdateBy());
            }

            collectAllId(result, header);

            // TRANSACTION
            List<T> transactions = getTransactions(header);
            if (ObjectUtils.isNotEmpty(transactions)) {
                for (T transaction : transactions) {

                    if (ObjectUtils.isNotEmpty(transaction.getItemCode())) {
                        result.addItemCode(transaction.getItemCode());
                    }
                    if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
                        result.addWarehouseCode(transaction.getWarehouseCode());
                    }
                    if (ObjectUtils.isNotEmpty(transaction.getSiteCode())) {
                        result.addSiteCode(transaction.getSiteCode());
                    }
                    if (ObjectUtils.isNotEmpty(transaction.getRefCode())) {
                        result.addRefCode(transaction.getRefCode());
                    }

                    collectAllId(result, transaction);
                }
            }
        }

        return result;
    }

    // Lay du lieu dung chung trong DB song song
    protected ExportResponse<H> loadReferences(
            RequestContext context,
            IdCollector idCollector
    ) {
        ExportResponse<H> response = new ExportResponse<>();

        // Base Task
        List<ReferenceTask<?>> baseTasks = new ArrayList<>();

        baseTasks.add(new ReferenceTask<>(
                "UNIT",
                ApplicationConstants.ReferenceType.CRITICAL,
                ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                bind(referenceLoader.loadUnitInfoMap(context), response::setUnitInfoMap)
        ));

        if (!idCollector.getItemCodes().isEmpty()) {
            baseTasks.add(new ReferenceTask<>(
                    "ITEM",
                    ApplicationConstants.ReferenceType.CRITICAL,
                    ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                    bind(referenceLoader.loadItemMap(context, idCollector), response::setItemDTOMap)
            ));
        }

        if (!idCollector.getWarehouseCodes().isEmpty()) {
            baseTasks.add(new ReferenceTask<>(
                    "WAREHOUSE",
                    ApplicationConstants.ReferenceType.CRITICAL,
                    ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                    bind(referenceLoader.loadWarehouseMap(context, idCollector), response::setWarehouseDTOMap)
            ));
        }

        if (!idCollector.getSiteCodes().isEmpty()) {
            baseTasks.add(new ReferenceTask<>(
                    "SITE",
                    ApplicationConstants.ReferenceType.CRITICAL,
                    ApplicationConstants.ReferenceExpectation.NON_EMPTY,
                    bind(referenceLoader.loadSiteMap(context, idCollector), response::setSiteDTOMap)
            ));
        }

        baseTasks.add(new ReferenceTask<>(
                "PUR_TYPE",
                ApplicationConstants.ReferenceType.OPTIONAL,
                ApplicationConstants.ReferenceExpectation.ANY,
                bind(referenceLoader.loadPurTypeMap(context, idCollector), response::setPurTypeCodeDTOMap)
        ));

        // Tat ca future da duoc khoi tao song song. Join qua ReferenceTask de
        // vua cho du du lieu, vua chuan hoa loi critical theo tung nguon.
        baseTasks.forEach(ReferenceTask::join);

        // ADDITIONAL
        loadAdditionalReferences(context, idCollector, response);

        // ===== USER / COMPANY =====
        loadUserAndCompany(context, idCollector, response);

        return response;
    }

    private void loadUserAndCompany(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<H> response
    ) {
        try {
            response.setUserInfoMap(
                    referenceLoader.userService.getUserInfo(context.getCompanyId(), idCollector.getUserIds())
            );
            response.setCompanyMap(
                    referenceLoader.userService.getCompanies(context.getCompanyId(), Set.of(context.getCompanyId()))
            );
        } catch (Exception e) {
            throw new BusinessException("1997", "---> Failed to load USER / COMPANY info", e);
        }
    }

    protected abstract void collectAllId(IdCollector idCollector, H header);

    protected abstract void collectAllId(IdCollector idCollector, T transaction);

    protected abstract Long getHeaderId(H header);

    protected abstract String getSiteCode(H header);

    protected abstract String getEntityName();

    protected abstract String getRootType();

    protected abstract List<H> getHeaders(RequestContext context, Set<Long> ids);

    protected abstract List<T> getTransactions(H header);

    protected void bindInfoHeader(RequestContext context, Map<String, Object> data, H header, ExportResponse<H> response) {
        Map<String, Object> createBy = response.getUserInfoMap().getOrDefault(header.getCreateBy(), new HashMap<>());
        data.put("createBy", MapUtils.getString(createBy, "fullName", header.getCreateBy()));

        if (!Objects.equals(header.getCreateBy(), header.getUpdateBy())) {
            Map<String, Object> updateBy = response.getUserInfoMap().getOrDefault(header.getUpdateBy(), new HashMap<>());
            data.put("updateBy", MapUtils.getString(updateBy, "fullName", header.getUpdateBy()));
        }

        data.put("code", header.getCode());
        data.put("createDate", DateUtils.formatDate(header.getCreateDate(), DateUtils.PATTERN_DATE_FORMAT_DMY));
        data.put("modifiedDate", DateUtils.formatDate(header.getModifiedDate(), DateUtils.PATTERN_DATE_FORMAT_DMY));

        // Trang thai
        data.put("statusName", ApplicationConstants.CommonStatus.toText(header.getStatus()));
    }

    protected abstract void bindInfoBusinessHeader(RequestContext context, Map<String, Object> data, H header, ExportResponse<H> response);

    @SuppressWarnings("unchecked")
    protected void bindInfoBusinessWorkflow(
            RequestContext context,
            Map<String, Object> data,
            Long id,
            String entityName,
            String rootType,
            Integer status
    ) {
        if (ObjectUtils.isEmpty(id)) {
            return;
        }

        // Call workflow service
        List<Map<String, Object>> workflowApiHistoryByApps = workflowApi.getHistoryByApp(context, id, entityName, rootType);
        Map<String, Object> workflow = ObjectUtils.isNotEmpty(workflowApiHistoryByApps) ? workflowApiHistoryByApps.getLast() : null;

        if (ObjectUtils.isEmpty(workflow)) {
            return;
        }

        List<Map<String, Object>> workflowInfos = new ArrayList<>();

        // process_key
        // String processKey = MapUtils.getString(workflow, "processKey");

        // business_code
        // Map<String, Object> wfData = (Map<String, Object>) workflow.get("data");
        // String businessCode = extractBusinessCode(wfData);

        // Collect responsibleIds
        Set<String> responsibleIds = new HashSet<>();

        List<Map<String, Object>> activities = (List<Map<String, Object>>) workflow.get("activities");

        if (ObjectUtils.isEmpty(activities)) {
            return;
        }

        for (Map<String, Object> activity : activities) {
            List<Map<String, Object>> tasks = (List<Map<String, Object>>) activity.get("tasks");

            if (ObjectUtils.isEmpty(tasks)) {
                continue;
            }

            for (Map<String, Object> task : tasks) {
                String responsibleId = MapUtils.getString(task, "responsibleId");
                if (StringUtils.isNotBlank(responsibleId)) {
                    responsibleIds.add(responsibleId);
                }
            }
        }

        // Call user service
        Map<String, Map<String, Object>> userMap = Map.of();
        if (!responsibleIds.isEmpty()) {
            try {
                userMap = referenceLoader.userService.getUserInfo(context.getCompanyId(), responsibleIds);
            } catch (Exception ignore) {

            }
        }

        // Map activities -> tasks
        for (Map<String, Object> activity : activities) {
            // build stateCode -> stateName map
            Map<String, String> stateMap = new HashMap<>();
            List<Map<String, Object>> states =
                    (List<Map<String, Object>>) activity.get("states");

            if (ObjectUtils.isNotEmpty(states)) {
                for (Map<String, Object> state : states) {
                    String code = MapUtils.getString(state, "code");
                    String name = MapUtils.getString(state, "name");
                    if (code != null) {
                        stateMap.put(code, name);
                    }
                }
            }

            List<Map<String, Object>> tasks = (List<Map<String, Object>>) activity.get("tasks");

            if (ObjectUtils.isEmpty(tasks)) {
                continue;
            }

            for (Map<String, Object> task : tasks) {
                Map<String, Object> wfInfo = new HashMap<>();

                // wfInfo.put("businessCode", businessCode);
                // wfInfo.put("processKey", processKey);
                wfInfo.put("taskName", MapUtils.getString(task, "name"));

                // closeOn: Clean format dd/MM/yyyy HH:mm:ss without timezone string (chỉ xuất khi phiếu ở trạng thái phê duyệt)
                if (Objects.equals(ApplicationConstants.STATUS_APPROVED, status)) {
                    Object closeOnObj = task.get("closeOn");
                    String closeOnFormatted = DateUtils.parseDateTime(closeOnObj);
                    wfInfo.put("closeOn", closeOnFormatted);
                } else {
                    wfInfo.put("closeOn", null);
                }

                // state_name
                String stateCode = MapUtils.getString(task, "state");
                wfInfo.put("stateName", stateMap.get(stateCode));

                // responsible
                String responsibleId = MapUtils.getString(task, "responsibleId");
                wfInfo.put("responsibleId", responsibleId);

                Map<String, Object> user = responsibleId != null ? userMap.get(responsibleId) : null;

                wfInfo.put("responsibleName", user != null ? MapUtils.getString(user, "fullName") : null);

                workflowInfos.add(wfInfo);
            }
        }
        data.put("workflowInfos", workflowInfos);
    }

    @SuppressWarnings("unchecked")
    private String extractBusinessCode(Map<String, Object> data) {
        if (data == null) return null;

        Map<String, Object> po = (Map<String, Object>) data.get("po_header");
        if (po != null && po.get("code") != null) {
            return po.get("code").toString();
        }

        Map<String, Object> pr = (Map<String, Object>) data.get("pr_header");
        if (pr != null && pr.get("code") != null) {
            return pr.get("code").toString();
        }

        return data.get("code") != null ? data.get("code").toString() : null;
    }

    protected void bindInfoTransaction(RequestContext context, Map<String, Object> data, H header, T transaction, ExportResponse<H> response) {
        // Lay du lieu hang hoa
        ItemDTO itemDTO = response.getItemDTOMap().getOrDefault(transaction.getItemCode(), new ItemDTO());
        data.put("itemCode", itemDTO.getCode());
        data.put("itemName", itemDTO.getName());

        // Lay du lieu Kho
        if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().getOrDefault(transaction.getWarehouseCode(), new WarehouseDTO());
            data.put("warehouseCode", warehouseDTO.getCode());
            data.put("warehouseName", warehouseDTO.getName());
        }

        // Lay du lieu Site
        if (ObjectUtils.isNotEmpty(transaction.getSiteCode())) {
            SiteDTO siteDTO = response.getSiteDTOMap().getOrDefault(transaction.getSiteCode(), new SiteDTO());
            data.put("siteCode", siteDTO.getCode());
            data.put("siteName", siteDTO.getName());
        }

        data.put("refHeaderCode", ObjectUtils.isNotEmpty(transaction.getRefHeaderCode()) ? transaction.getRefHeaderCode() : StringUtils.EMPTY);
        data.put("quantity", ObjectUtils.isNotEmpty(transaction.getQuantity()) ? transaction.getQuantity() : StringUtils.EMPTY);
    }

    protected abstract void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, H header, T transaction, ExportResponse<H> response);

    protected abstract void loadAdditionalReferences(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<H> response
    );

    protected Map<String, Object> safeGetMap(Map<Long, Map<String, Object>> source, Long id) {
        return id == null ? Collections.emptyMap() : source.getOrDefault(id, Collections.emptyMap());
    }

    protected <K, V> V safeGet(
            Map<K, V> map,
            K key,
            Supplier<V> defaultSupplier
    ) {
        if (map == null || key == null) {
            return defaultSupplier.get();
        }
        return map.getOrDefault(key, defaultSupplier.get());
    }

    protected String safeFormatDate(Instant instant, String pattern) {
        return instant == null
                ? StringUtils.EMPTY
                : DateUtils.formatDate(instant, pattern);
    }

    protected String safeFormatDate(Instant date) {
        return safeFormatDate(date, DateUtils.PATTERN_DATE_FORMAT_DMY);
    }

    protected <Z> CompletableFuture<Z> bind(
            CompletableFuture<Z> future,
            Consumer<Z> binder
    ) {
        return future.thenApply(data -> {
            binder.accept(data);
            return data;
        });
    }

}
