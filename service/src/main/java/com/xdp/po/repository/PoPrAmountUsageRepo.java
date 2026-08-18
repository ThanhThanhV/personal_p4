package com.xdp.po.repository;

import com.xdp.po.model.PoPrAmountUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PoPrAmountUsageRepo extends JpaRepository<PoPrAmountUsage, Long> {

    Optional<PoPrAmountUsage> findByPoDetailId(Long poDetailId);

    List<PoPrAmountUsage> findByPoHeaderId(Long poHeaderId);

    void deleteByPoHeaderId(Long poHeaderId);

    void deleteByPoDetailIdIn(Set<Long> poDetailIds);

    @Query("SELECT COALESCE(SUM(u.amount), 0) FROM PoPrAmountUsage u " +
            "WHERE u.prDetailId = :prDetailId AND u.poDetailId NOT IN :excludePoDetailIds")
    BigDecimal sumAmount(@Param("prDetailId") Long prDetailId, @Param("excludePoDetailIds") Set<Long> excludePoDetailIds);

    /**
     * Tong amount da dung theo tung dong PR, CHI tinh cac PO da duyet (po_header.status = 1) -
     * dung de xet dong PR header (thay the RefUsageRepo.getRefUsageSummaryWithPR).
     * INNER JOIN co chu dich: dong PR chua tung duoc PO nao (ke ca nhap) keo toi se KHONG xuat hien
     * trong ket qua, giu dung hanh vi cu cua ref_usage (dong PR chua dung se lam PR khong duoc dong).
     */
    @Query(
            value = """
                    SELECT
                        prt.id AS prDetailId,
                        prh.code AS prHeaderCode,
                        (prt.total_amount - SUM(u.amount)) AS remainAmount
                    FROM {h-schema}po_pr_amount_usage u
                    JOIN {h-schema}po_header poh ON poh.id = u.po_header_id
                    JOIN {h-schema}pr_transaction prt ON prt.id = u.pr_detail_id
                    JOIN {h-schema}pr_header prh ON prh.id = prt.header_id
                    WHERE u.company_id = :cid
                      AND u.status = 1
                      AND poh.status = 1
                      AND prh.status = 1
                      AND prh.code IN :prHeaderCodes
                    GROUP BY prt.id, prh.code, prt.total_amount
                    """,
            nativeQuery = true
    )
    List<PoPrAmountUsageCloseSummary> getApprovedAmountSummaryByPrHeaderCodes(
            @Param("cid") Long cid,
            @Param("prHeaderCodes") Set<String> prHeaderCodes
    );

    interface PoPrAmountUsageCloseSummary {
        Long getPrDetailId();
        String getPrHeaderCode();
        BigDecimal getRemainAmount();
    }
}
