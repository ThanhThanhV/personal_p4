package com.xdp.po.integration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.factory.PoTransactionExtensionFactory;
import com.xdp.po.model.PoHeader;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Bản đầy đủ của đơn mua hàng cho bên tích hợp SAP đọc.
 *
 * <p>Đưa PO về đúng khuôn mà Đơn bán hàng / Khách hàng / Nhà cung cấp đang dùng: Kafka chỉ báo tin
 * (id + hành động), connector gọi ngược {@code GET /po-header/sap-push-dto/{id}} lấy bản đầy đủ.
 *
 * <p><b>Vì sao phải đổi.</b> Bản cũ ({@code SapPoProcess}) tự dựng payload ngay trong service này rồi
 * nhét cả vào Kafka, nên tồn tại HAI hợp đồng phải khớp nhau bằng tay — và chúng đã lệch: bên gửi đặt
 * khoá {@code siteCode}/{@code warehouseCode}, bên nhận đọc {@code siteId}/{@code warehouseId}.
 * {@code PoSyncEvent} khai {@code @JsonIgnoreProperties(ignoreUnknown = true)} nên khoá lệch bị nuốt
 * IM LẶNG, {@code PLANT} tới SAP là rỗng — mà plant là trường bắt buộc.
 *
 * <p><b>Điều quan trọng nhất ở đây: {@code extData}.</b> Các trường riêng của Stavian —
 * {@code incotermVersionId}, {@code incotermTermId}, {@code originPointId} (POL),
 * {@code destinationPointId} (POD), {@code purchaserId}, {@code paymentMethodId} — KHÔNG nằm trên
 * entity lõi {@link PoHeader} mà ở bảng mở rộng {@code sta_po_header_ext}, chỉ lấy được qua
 * {@code loadExtraFields()}. Bản cũ nhận thẳng entity lõi nên không nhìn thấy chúng, và đó là lý do
 * SAP không bao giờ nhận được incoterm version / POL / POD / người mua. Dòng hàng cũng vậy với
 * {@code sta_po_transaction_ext}.
 *
 * <p>Ngày trả về dạng {@code yyyyMMdd} theo múi giờ chứng từ — SAP nhận đúng dạng đó, quy đổi ở đây
 * một lần thay vì để mỗi bên tự đoán.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PoSapPushService {

    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Value("${spring.jackson.time-zone:Asia/Ho_Chi_Minh}")
    private String zone;

    private final PoHeaderRepo poHeaderRepo;
    private final PoTransactionRepo poTransactionRepo;
    private final PoHeaderExtensionFactory poHeaderExtFactory;
    private final PoTransactionExtensionFactory poTransactionExtFactory;
    private final ObjectMapper objectMapper;

    /*
     * BẮT BUỘC có giao dịch: itemPayloads dùng repo trả Stream, mà truy vấn dạng luồng cần một
     * giao dịch bao ngoài để giữ kết nối mở suốt lúc duyệt. Gọi thẳng từ controller (không giao
     * dịch) thì Hibernate ném "streaming query method without a surrounding transaction" và
     * endpoint trả database_error — đo trên UAT 16/09/2026.
     *
     * readOnly vì đây thuần đọc; cũng cho phép đi replica nếu sau này tách đọc/ghi.
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Map<String, Object> buildPushData(RequestContext context, Long id) {
        Long cid = context.getCompanyId();
        PoHeader header = poHeaderRepo.findByCompanyIdAndId(cid, id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        Map<String, Object> data = objectMapper.convertValue(header, new TypeReference<Map<String, Object>>() { });
        data.put("companyId", cid);

        // Ngày SAP cần, chốt sẵn dạng yyyyMMdd để connector khỏi phải đoán múi giờ.
        data.put("docDate", ymd(header.getOrderRequestDate()));

        /*
         * Trường mở rộng của tenant. Gộp PHẲNG vào cùng mức với trường lõi thay vì lồng dưới khoá
         * "extData": connector chỉ việc đọc theo tên, không phải biết tenant nào có bảng mở rộng nào.
         * Tenant Core trả Map rỗng nên không có gì để gộp — vẫn chạy bình thường.
         */
        data.putAll(poHeaderExtFactory.get(cid).loadExtraFields(context, id));

        data.put("items", itemPayloads(context, cid, id));
        return data;
    }

    private List<Map<String, Object>> itemPayloads(RequestContext context, Long cid, Long headerId) {
        List<Map<String, Object>> items = new ArrayList<>();
        try (Stream<PoTransactionDTO> stream =
                     poTransactionRepo.getPoTransactionDTOsBy(cid, headerId, Set.of(-1L), Set.of(-1L), -1)) {
            List<PoTransactionDTO> lines = stream.toList();
            int no = 0;
            for (PoTransactionDTO t : lines) {
                Map<String, Object> m = objectMapper.convertValue(t, new TypeReference<Map<String, Object>>() { });
                m.put("deliveryDate", ymd(t.getPromiseDate()));

                /*
                 * Số thứ tự dòng (EBELP). SAP đánh theo bước 10 — 00010, 00020… Đặc tả để "Auto",
                 * nhưng gửi sẵn thì thứ tự dòng bên SAP khớp thứ tự người dùng nhìn thấy trên CRM;
                 * để SAP tự đánh thì hai bên có thể lệch và không đối chiếu được khi có sự cố.
                 */
                no += 10;
                m.put("itemNo", String.format("%05d", no));

                m.putAll(poTransactionExtFactory.get(cid).loadExtraFields(context, t.getId()));
                items.add(m);
            }
        }
        return items;
    }

    /** Rỗng trả null để SAP tự báo thiếu trường, không lấp bằng ngày hôm nay. */
    private String ymd(Instant at) {
        return at == null ? null : YYYYMMDD.format(at.atZone(ZoneId.of(zone)));
    }
}
