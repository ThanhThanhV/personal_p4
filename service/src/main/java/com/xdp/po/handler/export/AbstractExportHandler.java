package com.xdp.po.handler.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.po.service.external.ExecuteMdService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import com.xdp.storage.share.dto.*;
import com.xdp.storage.share.external.AttachmentShareApi;
import com.xdp.storage.share.external.AttachmentShareV2Api;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

@Slf4j
public abstract class AbstractExportHandler<H extends XDPBaseDTO, T extends BaseTransactionDTO> implements ExportHandler {

    @Value("${spring.application.name:scm-po-service}")
    protected String application;

    protected final ObjectMapper mapper = new ObjectMapper();

    @Autowired
    protected ItemClient itemClient;

    @Autowired
    protected WarehouseClient warehouseClient;

    @Autowired
    protected SiteClient siteClient;

    @Autowired
    protected ExecuteMdService executeMdService;

    @Autowired
    protected AttachmentShareApi attachmentShareApi;

    @Autowired
    protected AttachmentShareV2Api attachmentShareV2Api;

    @Autowired
    @Qualifier("ioPool")
    protected ExecutorService IO_POOL;

    @Autowired
    @Qualifier("cpuPool")
    protected ExecutorService CPU_POOL;

    @PreDestroy
    public void shutdownPools() {
        log.info("---> Shutting down common thread pools ---> AbstractImportHandler()");
        IO_POOL.shutdown();
        CPU_POOL.shutdown();
    }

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

        // Lay du lieu File
        AttachmentResponse attachmentResponse = getAttachment(context, exportType);

        // Lay du lieu Headers
        List<H> headers = getHeaders(context, request.getIds());

        // Lay du lieu dung chung
        ExportResponse<H> response = initData(context, headers);

        headers.forEach(header -> {
            List<Map<String, Object>> fillTransactions = new ArrayList<>();
            Map<String, Object> fillHeader = new HashMap<>();

            // Bind header
            bindInfoHeader(context, fillHeader, header, response);

            for (T transaction : getTransactions(header)) {
                Map<String, Object> fillTransaction = new HashMap<>();
                // Bind Info transaction
                bindInfoTransaction(context, fillTransaction, header, transaction, response);

                // Bind Info Business Transaction
                bindInfoBusinessTransaction(context, fillTransaction, header, transaction, response);

                // Add du lieu
                fillTransactions.add(fillTransaction);
            }
            fillHeader.put("transactions", fillTransactions);

            // Clone File
            AttachmentActionResponse attachmentActionResponse = cloneAttachment(context, attachmentResponse, header.getId());

            // Xu ly Fill du lieu
            Map<String, Object> actionResult = actionFillAttachment(context, header.getId(), fillHeader, attachmentActionResponse);
            infos.add(actionResult);
        });

        result.setInfos(infos);
        return result;
    }

    public AttachmentResponse getAttachment(RequestContext context, ApplicationConstants.ExportType exportType) {
        Map<String, Object> templateData =
                executeMdService.getTemplateDataByGroup(context, getTemplate().getValue());

        if (ObjectUtils.isEmpty(templateData)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_template);
        }

        if (!isTemplateFormatSupported(templateData, exportType)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_found_file_format);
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
                                                    AttachmentActionResponse attachment) {
        ActionRequest actionRequest = MapperUtils.map(attachment, ActionRequest.class);
        actionRequest.setCompanyId(context.getCompanyId());
        actionRequest.setRequester(context.getRequester());

        String locate = Optional.ofNullable(context.getLocale()).orElse("vi");

        Map<String, Object> props = new HashMap<>(data);
        actionRequest.setProps(props);
        actionRequest.setAction(Set.of(ApplicationConstants.AttachmentAction.fill.name()));
        actionRequest.setIds(Set.of(attachment.getId()));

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

        // Query song song du lieu
        ExportResponse<H> response = loadReferences(context, idCollector);

        // Query khac (Bo sung lay du lieu mo rong...
        enrichReferences(context, idCollector, response);

        // Gan du lieu Headers
        response.setHeaders(headers);

        return response;
    }

    private IdCollector collectAllIds(List<H> headers) {
        IdCollector idCollector = new IdCollector();

        List<CompletableFuture<Void>> tasks = headers.stream()
                .map(header -> CompletableFuture.runAsync(() -> {
                    if (ObjectUtils.isNotEmpty(getSiteId(header))) {
                        idCollector.addSiteId(getSiteId(header));
                    }

                    for (T transaction : getTransactions(header)) {
                        if (ObjectUtils.isNotEmpty(transaction.getItemId())) {
                            idCollector.addItemId(transaction.getItemId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getWarehouseId())) {
                            idCollector.addWarehouseId(transaction.getWarehouseId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getSiteId())) {
                            idCollector.addSiteId(transaction.getSiteId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getRefCode())) {
                            idCollector.addRefCode(transaction.getRefCode());
                        }
                    }
                }, CPU_POOL))
                .toList();

        CompletableFuture.allOf(
                tasks.toArray(new CompletableFuture[0])
        ).join();

        return idCollector;
    }

    // Lay du lieu dung chung trong DB song song
    protected ExportResponse<H> loadReferences(
            RequestContext context,
            IdCollector idCollector
    ) {
        ExportResponse<H> response = new ExportResponse<>();

        try {
            // Lay danh sach du lieu Item
            Set<Long> filterItemIds = new HashSet<>(idCollector.getItemIds());
            CompletableFuture<Map<Long, ItemDTO>> itemF =
                    CompletableFuture.supplyAsync(
                            () -> itemClient.getMapByIds(context, filterItemIds),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Item: ", e);
                        return Map.of();
                    });

            // Lay du lieu Warehouse
            CompletableFuture<Map<Long, WarehouseDTO>> warehouseF =
                    CompletableFuture.supplyAsync(
                            () -> warehouseClient.getMapByIds(context, idCollector.getWarehouseIds()),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Warehouse: ", e);
                        return Map.of();
                    });

            // Lay du lieu Site
            CompletableFuture<Map<Long, SiteDTO>> siteF =
                    CompletableFuture.supplyAsync(
                            () -> siteClient.getMapByIds(context, idCollector.getSiteIds()),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Site: ", e);
                        return Map.of();
                    });

            // Cho tat ca
            CompletableFuture.allOf(itemF, warehouseF, siteF).join();

            // Result
            response.setItemDTOMap(itemF.join());
            response.setWarehouseDTOMap(warehouseF.join());
            response.setSiteDTOMap(siteF.join());

            return response;
        } catch (CompletionException e) {
            throw new BusinessException("---> Failed to load reference data: ", e.getCause());
        }
    }

    private boolean isTemplateFormatSupported(
            Map<String, Object> templateData,
            ApplicationConstants.ExportType exportType
    ) {
        Object formatTypeObj = templateData.get("formatType");
        if (!(formatTypeObj instanceof String formatType) || formatType.isBlank()) {
            return false;
        }

        Set<String> templateExtensions = Arrays.stream(formatType.split(ApplicationConstants.Symbol.COMMA.getValue()))
                .map(String::trim)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        return exportType.getExtensions().stream()
                .map(String::toLowerCase)
                .anyMatch(templateExtensions::contains);
    }


    protected abstract Long getHeaderId(H header);

    protected abstract Long getSiteId(H header);

    protected abstract List<H> getHeaders(RequestContext context, Set<Long> ids);

    protected abstract List<T> getTransactions(H header);

    protected abstract void bindInfoHeader(RequestContext context, Map<String, Object> data, H header, ExportResponse<H> response);

    protected void bindInfoTransaction(RequestContext context, Map<String, Object> data, H header, T transaction, ExportResponse<H> response) {
        // Lay du lieu hang hoa
        ItemDTO itemDTO = response.getItemDTOMap().get(transaction.getItemId());
        data.put("itemCode", itemDTO.getCode());
        data.put("itemName", itemDTO.getName());

        // Lay du lieu Kho
        if (ObjectUtils.isNotEmpty(transaction.getWarehouseId())) {
            WarehouseDTO warehouseDTO = response.getWarehouseDTOMap().get(transaction.getWarehouseId());
            data.put("warehouseCode", warehouseDTO.getCode());
            data.put("warehouseName", warehouseDTO.getName());
        }

        // Lay du lieu Site
        if (ObjectUtils.isNotEmpty(transaction.getSiteId())) {
            SiteDTO siteDTO = response.getSiteDTOMap().get(transaction.getSiteId());
            data.put("siteCode", siteDTO.getCode());
            data.put("siteName", siteDTO.getName());
        }
    }

    protected abstract void bindInfoBusinessTransaction(RequestContext context, Map<String, Object> data, H header, T transaction, ExportResponse<H> response);

    protected abstract void enrichReferences(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<H> response
    );

}
