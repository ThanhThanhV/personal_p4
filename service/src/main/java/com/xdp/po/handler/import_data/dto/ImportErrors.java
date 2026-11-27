package com.xdp.po.handler.import_data.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.lib.utils.MessageContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.apache.commons.lang3.ObjectUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Lỗi import theo khóa đầu phiếu và checkId của dòng nguồn")
public class ImportErrors {

    @Schema(description = "Lỗi theo checkId đầu phiếu")
    Map<Long, List<InfoMessageDTO>> headers = new LinkedHashMap<>();

    @Schema(description = "Lỗi theo checkId dòng import, mỗi lỗi có field và thông báo chi tiết")
    Map<Long, List<InfoMessageDTO>> transactions = new LinkedHashMap<>();

    public boolean hasError() {
        return !headers.isEmpty() || !transactions.isEmpty();
    }

    public void addHeader(Long headerId, String field, ApplicationConstants.ValidationCode code, Object... args) {
        headers
                .computeIfAbsent(headerId, k -> new ArrayList<>())
                .add(buildMessage(field, code, args));
    }

    public void addTransaction(Long transactionId, String field, ApplicationConstants.ValidationCode code, Object... args) {
        transactions
                .computeIfAbsent(transactionId, k -> new ArrayList<>())
                .add(buildMessage(field, code, args));
    }

    private InfoMessageDTO buildMessage(String field, ApplicationConstants.ValidationCode code, Object... args) {
        return InfoMessageDTO.builder()
                .field(field)
                .message(MessageContext.getMessage(code.getMsg(), args))
                .build();
    }

    public void addTransactionErrors(Map<Long, List<InfoMessageDTO>> infoMessages) {
        if (ObjectUtils.isEmpty(infoMessages)) {
            return;
        }

        infoMessages.forEach((transactionId, messages) -> {
            if (ObjectUtils.isEmpty(messages)) {
                return;
            }

            transactions
                    .computeIfAbsent(transactionId, k -> new ArrayList<>())
                    .addAll(messages);
        });
    }

}
