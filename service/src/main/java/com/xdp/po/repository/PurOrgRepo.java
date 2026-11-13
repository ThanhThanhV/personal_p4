package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.scm_po.sdk.dto.PurOrgDTO;
import com.xdp.scm_po.sdk.dto.projection.PurOrgProjection;
import com.xdp.scm_po.sdk.dto.response.BasePurOrg;
import com.xdp.po.model.PurOrg;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PurOrgRepo extends BaseRepo<PurOrg, Long> {

    @Query(value = """
            SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(:key, 0))
            """, nativeQuery = true)
    Integer lockPurchasing(@Param("key") String key);

    List<PurOrg> findByCompanyIdAndCodeIn(Long companyId, Collection<String> codes);

    Optional<PurOrg> findByCompanyIdAndTypeAndCode(Long cid, String type, String code);

    Optional<PurOrg> findByCompanyIdAndCode(Long cid, String code);

    @Query("""
            select c.code from PurOrg c where c.companyId= :companyId and c.type= :type and c.code in :codes
            """)
    List<String> getCode(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    @Query("""
            select c from PurOrg c where c.companyId= :companyId and c.type= :type and c.code in :codes
            """)
    Stream<PurOrg> getPurOrgByCodes(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    Optional<PurOrg> findByCompanyIdAndId(Long cid, Long id);

    @Query("""
            select new com.xdp.scm_po.sdk.dto.response.BasePurOrg(c.id, c.parentId, c.code, c.name, c.type, c.description, c.status)
            from PurOrg c where c.companyId = :cid and c.id in :ids
            """)
    Stream<BasePurOrg> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT po
            FROM PurOrg po
            WHERE po.companyId = :companyId
              AND (
                   LOWER(CONCAT(
                       COALESCE(po.code, ''),
                       COALESCE(po.name, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND ('#' = :type OR po.type = :type)
              AND (-1 = :status OR po.status = :status)
            ORDER BY po.createDate DESC
            """)
    Page<PurOrg> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT DISTINCT po.*
                    FROM {h-schema}pur_org po
                    JOIN {h-schema}pur_group pg ON pg.id = :purGroupId
                    JOIN {h-schema}involve i ON i.entity = 'PurGroup'
                        AND i.entity_id = pg.id
                        AND ('#' = :uid OR i.involve_id = :uid)
                    WHERE po.company_id = :cid
                      AND i.company_id = :cid
                      AND EXISTS (
                            SELECT 1
                            FROM unnest(pg.orgs) o
                            WHERE o = po.id
                          );
                    """,
            nativeQuery = true)
    // Quyền nghiệp vụ lấy từ MD SDK; query mirror chỉ giữ cho giai đoạn loại bỏ PO cũ.
    @Deprecated(forRemoval = true)
    Stream<PurOrg> getListByPurGroupId(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("purGroupId") Long purGroupId
    );

    @Query(
            value = """
                    SELECT
                        po.id                   AS id,
                        po.parent_id            AS parentId,
                        po.code                 AS code,
                        po.name                 AS name,
                        po.description          AS description,
                        po.type                 AS type,
                        po.status               AS status,
                        po.orgs                 AS orgs
                    FROM {h-schema}pur_org po
                    WHERE po.company_id = :cid
                       AND (-1 = :status OR po.status = :status)
                    """,
            nativeQuery = true)
    Stream<PurOrgProjection> getList(
            @Param("cid") Long cid,
            @Param("status") Integer status
    );

    @Query(
            value = """
                    WITH pg_scope AS (
                        SELECT DISTINCT
                               pg.id        AS pur_group_id,
                               o            AS org_id
                        FROM {h-schema}pur_group pg
                        JOIN {h-schema}involve i
                          ON i.entity = 'PurGroup'
                         AND i.entity_id = pg.id
                         AND i.company_id = :cid
                         AND pg.status = 1
                        CROSS JOIN unnest(pg.orgs) o
                        WHERE '#' = :uid OR i.involve_id = :uid
                    )
                    SELECT DISTINCT
                        po.id                   AS id,
                        po.parent_id            AS parentId,
                        po.code                 AS code,
                        po.name                 AS name,
                        po.description          AS description,
                        po.type                 AS type,
                        po.status               AS status,
                        po.orgs                 AS orgs,
                        pg_scope.pur_group_id   AS purGroupId
                    FROM {h-schema}pur_org po
                    JOIN pg_scope
                      ON pg_scope.org_id = po.id
                    WHERE po.company_id = :cid
                       OR '#' = :uid;
                    """,
            nativeQuery = true)
    // Quyền nghiệp vụ lấy từ MD SDK; query mirror chỉ giữ cho giai đoạn loại bỏ PO cũ.
    @Deprecated(forRemoval = true)
    Stream<PurOrgProjection> getListByUser(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Query(
            value = """
                    WITH pg_scope AS (
                        SELECT DISTINCT
                               pg.id AS pur_group_id,
                               o     AS org_id
                        FROM {h-schema}pur_group pg
                        CROSS JOIN unnest(pg.orgs) o
                        WHERE pg.company_id = :cid
                          AND pg.status = 1
                    )
                    SELECT DISTINCT
                        po.id                  AS id,
                        po.parent_id           AS parentId,
                        po.code                AS code,
                        po.name                AS name,
                        po.description         AS description,
                        po.type                AS type,
                        po.status              AS status,
                        po.orgs                AS orgs,
                        pg_scope.pur_group_id  AS purGroupId,
                        CASE
                            WHEN :uid = '#' THEN true
                            WHEN EXISTS (
                                SELECT 1
                                FROM {h-schema}involve i
                                WHERE i.company_id = :cid
                                  AND i.entity = 'PurGroup'
                                  AND i.entity_id = pg_scope.pur_group_id
                                  AND i.involve_id = :uid
                            ) THEN true
                            ELSE false
                        END AS hasPermission
                    FROM {h-schema}pur_org po
                    JOIN pg_scope
                      ON pg_scope.org_id = po.id
                    WHERE po.company_id = :cid
                    """,
            nativeQuery = true)
    // Quyền nghiệp vụ lấy từ MD SDK; query mirror chỉ giữ cho giai đoạn loại bỏ PO cũ.
    @Deprecated(forRemoval = true)
    Stream<PurOrgProjection> getListByUserWithPermission(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Query("""
            SELECT c FROM PurOrg c WHERE c.companyId = :companyId AND c.parentId = :parentId AND c.status = :status
            """)
    List<PurOrg> findByCompanyIdAndParentIdAndStatus(@Param("companyId") Long companyId, @Param("parentId") Long parentId, @Param("status") Integer status);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PurOrgDTO(
                    po.id, po.code, po.name, po.type, po.description,
                    po.companyId, po.createDate, po.createBy, po.modifiedDate,
                    po.updateBy, po.version, po.status
                )
            FROM PurOrg po
            WHERE po.companyId = :cid
              AND (po.id IN :ids)
            """)
    Stream<PurOrgDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );
}
