package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.projection.ItemPriceProjection;
import com.xdp.po.dto.projection.PriceListHeaderProjection;
import com.xdp.po.model.PriceListHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PriceListHeaderRepo extends BaseRepo<PriceListHeader, Long> {

    Optional<PriceListHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PriceListHeader> findByCompanyIdAndId(Long cid, Long id);

    boolean existsByCompanyIdAndCode(Long cid, String code);

    @Query("SELECT plh.code FROM PriceListHeader plh WHERE plh.companyId = :cid AND plh.code IN :codes")
    List<String> getCode(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    @Query("SELECT plh FROM PriceListHeader plh WHERE plh.companyId = :cid AND plh.code IN :codes")
    Stream<PriceListHeader> getPriceListHeaderByCodes(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.id = (:id)
            """)
    Optional<PriceListHeaderProjection> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.code = (:code)
            """)
    Optional<PriceListHeaderProjection> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.id IN (:ids)
            """)
    Stream<PriceListHeaderProjection> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.code IN (:codes)
            """)
    Stream<PriceListHeaderProjection> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.supplier IN (:codes)
              AND (-1 = :status OR plh.status = 1)
            """)
    Stream<PriceListHeaderProjection> getBySupplierCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes,
            @Param("status") Integer status
    );

    @Query(value = """
            SELECT
                plh.id AS id,
                plh.code AS code,
                plh.name AS name,
                plh.type AS type,
                plh.supplier AS supplier,
                plh.priority AS priority,
                plh.from_effective_date AS fromEffectiveDate,
                plh.to_effective_date AS toEffectiveDate,
                plh.description AS description,
                plh.company_id AS companyId,
                plh.create_date AS createDate,
                plh.create_by AS createBy,
                plh.modified_date AS modifiedDate,
                plh.update_by AS updateBy,
                plh.version AS version,
                plh.status AS status
            FROM {h-schema}price_list_header plh
            WHERE plh.company_id = :cid
              AND (
                    LOWER(COALESCE(plh.code, '') || COALESCE(plh.name, '')) LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
              )
              AND ('#' IN (:suppliers) OR plh.supplier IN (:suppliers))
              AND (
                    CAST(:fromEffectiveDate AS timestamp) IS NULL
                    OR plh.from_effective_date IS NULL
                    OR plh.from_effective_date >= CAST(:fromEffectiveDate AS timestamp)
              )
              AND (
                    CAST(:toEffectiveDate AS timestamp) IS NULL
                    OR plh.to_effective_date IS NULL
                    OR plh.to_effective_date <= CAST(:toEffectiveDate AS timestamp)
              )
              AND (-1 IN (:statuses) OR plh.status IN (:statuses))
            ORDER BY plh.create_date DESC
            """,
            countQuery = """
                    SELECT COUNT(1)
                    FROM {h-schema}price_list_header plh
                    WHERE plh.company_id = :cid
                      AND (
                            LOWER(COALESCE(plh.code, '') || COALESCE(plh.name, '')) LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                      )
                      AND ('#' IN (:suppliers) OR plh.supplier IN (:suppliers))
                      AND (
                            CAST(:fromEffectiveDate AS timestamp) IS NULL
                            OR plh.from_effective_date IS NULL
                            OR plh.from_effective_date >= CAST(:fromEffectiveDate AS timestamp)
                      )
                      AND (
                            CAST(:toEffectiveDate AS timestamp) IS NULL
                            OR plh.to_effective_date IS NULL
                            OR plh.to_effective_date <= CAST(:toEffectiveDate AS timestamp)
                      )
                      AND (-1 IN (:statuses) OR plh.status IN (:statuses))
                    """,
            nativeQuery = true)
    Page<PriceListHeaderProjection> search(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromEffectiveDate") Instant fromEffectiveDate,
            @Param("toEffectiveDate") Instant toEffectiveDate,
            @Param("statuses") Set<Integer> statuses,
            Pageable pageable
    );

    @Query("""
            SELECT
                plh.id                  AS id,
                plh.code                AS code,
                plh.name                AS name,
                plh.type                AS type,
                plh.purTypes            AS purTypes,
                plh.supplier            AS supplier,
                plh.priority            AS priority,
                plh.fromEffectiveDate   AS fromEffectiveDate,
                plh.toEffectiveDate     AS toEffectiveDate,
                plh.description         AS description,
                plh.companyId           AS companyId,
                plh.createDate          AS createDate,
                plh.createBy            AS createBy,
                plh.modifiedDate        AS modifiedDate,
                plh.updateBy            AS updateBy,
                plh.version             AS version,
                plh.status              AS status
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND (
                    LOWER(CONCAT(
                        COALESCE(plh.code, ''),
                        COALESCE(plh.name, '')
                    ))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
              )
              AND ('#' IN :suppliers OR plh.supplier IN :suppliers)
              AND (plh.fromEffectiveDate >= COALESCE(:fromEffectiveDate, plh.fromEffectiveDate))
              AND (plh.toEffectiveDate <= COALESCE(:toEffectiveDate, plh.toEffectiveDate))
              AND (-1 IN :statuses OR plh.status IN :statuses)
            ORDER BY plh.createDate DESC
            """)
    Stream<PriceListHeaderProjection> list(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromEffectiveDate") Instant fromEffectiveDate,
            @Param("toEffectiveDate") Instant toEffectiveDate,
            @Param("statuses") Set<Integer> statuses
    );

    @Query(value = """
            WITH header_type AS (
                SELECT
                    h.id,
                    pt.code AS pur_type_code,
                    pt.name AS pur_type_name,
                    pt.type AS pur_type
                FROM {h-schema}price_list_header h
                JOIN unnest(h.pur_types) AS pt_code ON TRUE
                JOIN {h-schema}pur_type pt
                    ON pt.code = pt_code
                WHERE h.company_id = :cid
                    AND h.status = 1
                    AND ('#' IN (:purTypeCodes) OR pt.code IN (:purTypeCodes))
                    AND pt.type IN ('centralized', 'decentralized')
                    AND EXISTS (
                        SELECT 1
                        FROM {h-schema}price_list_transaction lt
                        WHERE lt.header_id = h.id
                            AND lt.item_id IN (:itemIds)
                            AND lt.status = 1
                  )
            ),
                        
            best_price_list AS (
                SELECT *
                FROM (
                    SELECT
                        t.item_id,
                        h.supplier,
                        t.unit_cost,
                        t.unit,
                        h.priority,
                        h.from_effective_date,
                        ht.pur_type_code,
                        ht.pur_type_name,
                        ht.pur_type,
                        ROW_NUMBER() OVER (
                            PARTITION BY t.item_id, t.unit, ht.pur_type_code
                            ORDER BY
                                -- 1. Uu tien phi tap trung
                                CASE WHEN ht.pur_type = 'decentralized' THEN 1 ELSE 2 END,
                       
                                -- 2. Uu tien con hieu luc
                                CASE
                                    WHEN h.to_effective_date IS NULL THEN 1
                                    WHEN h.to_effective_date >= NOW() THEN 1
                                    ELSE 2
                                END,
                       
                                -- 3. Lay ngay ket thuc lon nhat (NULL = vo han)
                                h.to_effective_date DESC NULLS FIRST,
                       
                                -- 4. priority
                                h.priority DESC,
                       
                                -- 5. Ngay hieu luc
                                h.from_effective_date DESC,
                      
                                -- 6. tie-breaker chong random
                                h.id DESC,
                                t.id DESC
                        ) AS rn
                    FROM {h-schema}price_list_transaction t
                    JOIN {h-schema}price_list_header h
                        ON t.header_id = h.id
                    JOIN header_type ht
                        ON ht.id = h.id
                    WHERE h.company_id = :cid
                        AND t.item_id IN (:itemIds)
                        AND h.status = 1
                        AND t.status = 1
                        AND EXISTS (
                            SELECT 1
                            FROM unnest(h.pur_types) AS pt_code
                            WHERE ('#' IN :purTypeCodes OR pt_code IN (:purTypeCodes))
                        )
                        AND h.from_effective_date <= NOW()
                        AND (h.to_effective_date IS NULL OR h.to_effective_date >= NOW())
                ) x
                WHERE rn = 1
            ),
                        
            best_bank AS (
                SELECT *
                FROM (
                    SELECT
                        b.item_id,
                        b.unit,
                        b.supplier,
                        b.last_cost,
                        b.last_update,
                        ROW_NUMBER() OVER (
                            PARTITION BY b.item_id, b.unit
                            ORDER BY b.last_update DESC, b.id DESC
                        ) AS rn
                    FROM {h-schema}item_price_bank b
                    WHERE b.company_id = :cid
                        AND b.item_id IN (:itemIds)
                ) x
                WHERE x.rn = 1
            )
                        
            SELECT
                pl.item_id          AS itemId,
                pl.unit             AS unit,
                pl.pur_type_code    AS purchaseTypeCode,
                pl.pur_type_name    AS purchaseTypeName,
                pl.pur_type         AS purchaseType,
                
                CASE
                WHEN pl.pur_type = 'decentralized' THEN 'Phi tập trung'
                WHEN pl.pur_type = 'centralized' THEN 'Tập trung'
                ELSE ''
                END AS purchaseName,
                
                pl.unit_cost        AS unitCost,
                
                (pl.pur_type = 'decentralized') AS locked,
                
                'Giá nguyên tắc'    AS source,
                'price_list'    AS sourceType,
                
                pl.supplier
                
                FROM best_price_list pl
                
                UNION ALL
                
                SELECT
                    pb.item_id          AS itemId,
                    pb.unit             AS unit,
                    'all'               AS purchaseTypeCode,
                    'all'               AS purchaseTypeName,
                    'centralized'       AS purchaseType,
                    
                    'Tập trung'         AS purchaseName,
                    
                    pb.last_cost        AS unitCost,
                    
                    FALSE               AS locked,
                    
                    'Giá lịch sử'       AS source,
                    'price_history'     AS sourceType,
                    
                    pb.supplier
                
                FROM best_bank pb
                
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM best_price_list pl
                    WHERE pl.item_id = pb.item_id
                    AND pl.unit = pb.unit
                );
            """, nativeQuery = true)
    Stream<ItemPriceProjection> getItemPrices(
            @Param("cid") Long cid,
            @Param("purTypeCodes") Set<String> purTypeCodes,
            @Param("itemIds") Set<Long> itemIds
    );

    @Modifying
    @Query("""
                UPDATE PriceListHeader h
                SET h.status = 0,
                    h.modifiedDate = :modifiedDate,
                    h.updateBy = :updateBy
                WHERE h.companyId = :cid
                  AND h.toEffectiveDate IS NOT NULL
                  AND h.toEffectiveDate < :expiredBefore
                  AND h.status = 1
            """)
    int closeExpiredPriceLists(
            @Param("cid") Long cid,
            @Param("expiredBefore") Instant expiredBefore,
            @Param("modifiedDate") Instant modifiedDate,
            @Param("updateBy") String updateBy
    );

    @Query("""
                SELECT DISTINCT h.companyId
                FROM PriceListHeader h
                WHERE h.toEffectiveDate IS NOT NULL
                  AND h.toEffectiveDate < :expiredBefore
                  AND h.status = 1
            """)
    Set<Long> findCompanyIdsHasExpiredPriceLists(@Param("expiredBefore") Instant expiredBefore);

}
