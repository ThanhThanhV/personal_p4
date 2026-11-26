package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.scm_po.sdk.dto.PurGroupDTO;
import com.xdp.scm_po.sdk.dto.projection.PurGroupProjection;
import com.xdp.scm_po.sdk.dto.response.BasePurGroup;
import com.xdp.po.model.PurGroup;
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
public interface PurGroupRepo extends BaseRepo<PurGroup, Long> {

    List<PurGroup> findByCompanyIdAndCodeIn(Long companyId, Collection<String> codes);

    Optional<PurGroup> findByCompanyIdAndTypeAndCode(Long cid, String type, String code);

    @Query("""
            select c.code from PurGroup c where c.companyId= :companyId and c.type= :type and c.code in :codes
            """)
    List<String> getCode(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    @Query("""
            select c from PurGroup c where c.companyId= :companyId and c.type= :type and c.code in :codes
            """)
    Stream<PurGroup> getPurGroupByCodes(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    Optional<PurGroup> findByCompanyIdAndId(Long cid, Long id);

    @Query("""
            select new com.xdp.scm_po.sdk.dto.response.BasePurGroup(c.id, c.parentId, c.code, c.name, c.type, c.description, c.status)
            from PurGroup c where c.companyId = :cid and c.id in :ids
            """)
    Stream<BasePurGroup> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT c FROM PurGroup c
            WHERE c.companyId = :companyId
            AND c.type = :type
            AND (LOWER(CONCAT(
            COALESCE(c.code, ''),
            COALESCE(c.name, '')))
            LIKE CONCAT('%', LOWER(:keyword), '%') OR :keyword = '#')  AND (-1 = :status OR c.status = :status)
            ORDER BY c.createDate DESC
            """)
    Page<PurGroup> findByCompanyIdAndType(
            @Param("companyId") Long companyId,
            @Param("type") String type,
            @Param("keyword") String keyword,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT pg
            FROM PurGroup pg
            WHERE pg.companyId = :companyId
              AND (
                   LOWER(CONCAT(
                       COALESCE(pg.code, ''),
                       COALESCE(pg.name, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND (:type = '#' OR pg.type = :type)
              AND (-1 = :status OR pg.status = :status)
            ORDER BY pg.createDate DESC
            """)
    Page<PurGroup> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT pg
            FROM PurGroup pg
            WHERE pg.companyId = :cid
              AND (-1 = :status OR pg.status = :status)
            ORDER BY pg.createDate DESC
            """)
    Stream<PurGroup> getList(
            @Param("cid") Long cid,
            @Param("status") Integer status
    );

    @Query(
            value = """
                    SELECT pg.*
                    FROM {h-schema}pur_group pg
                    WHERE pg.company_id = :cid
                        AND pg.status = 1
                        AND EXISTS (
                            SELECT 1
                            FROM {h-schema}involve i
                            WHERE i.company_id = :cid
                                AND i.entity = 'PurGroup'
                                AND i.entity_id = pg.id
                                AND i.involve_id = :uid
                        )
                    ORDER BY pg.create_date DESC
                    """,
            nativeQuery = true)
    // Quyền nghiệp vụ lấy từ MD SDK; query mirror chỉ giữ cho giai đoạn loại bỏ PO cũ.
    @Deprecated(forRemoval = true)
    Stream<PurGroup> getListByUser(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Query(value = """
            SELECT
                pg.id AS id,
                pg.code AS code,
                pg.name AS name,
                pg.status AS status,
                pg.description AS description,
                CASE
                    WHEN EXISTS (
                        SELECT 1
                        FROM {h-schema}involve i
                        WHERE i.entity_id = pg.id
                            AND i.entity = 'PurGroup'
                            AND i.company_id = :cid
                            AND i.involve_id = :uid
                    ) THEN true
                    ELSE false
                END AS hasPermission
            FROM {h-schema}pur_group pg
            WHERE pg.company_id = :cid
                AND (:status IS NULL OR pg.status = :status)
                AND (
                    :keyword IS NULL
                    OR :keyword = ''
                    OR LOWER(pg.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                    OR LOWER(pg.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                )
            ORDER BY pg.create_date DESC
            """, nativeQuery = true)
    // Quyền nghiệp vụ lấy từ MD SDK; query mirror chỉ giữ cho giai đoạn loại bỏ PO cũ.
    @Deprecated(forRemoval = true)
    Stream<PurGroupProjection> searchPurGroupWithPermission(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("status") Integer status
    );

    @Query("""
            SELECT c FROM PurGroup c WHERE c.companyId = :companyId AND c.parentId = :parentId AND c.status = :status
            """)
    List<PurGroup> findByCompanyIdAndParentIdAndStatus(@Param("companyId") Long companyId, @Param("parentId") Long parentId, @Param("status") Integer status);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PurGroupDTO(
                    pg.id, pg.code, pg.name, pg.type, pg.description,
                    pg.companyId, pg.createDate, pg.createBy, pg.modifiedDate,
                    pg.updateBy, pg.version, pg.status
                )
            FROM PurGroup pg
            WHERE pg.companyId = :cid
              AND (pg.id IN :ids)
            """)
    Stream<PurGroupDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    Stream<PurGroup> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);
}
