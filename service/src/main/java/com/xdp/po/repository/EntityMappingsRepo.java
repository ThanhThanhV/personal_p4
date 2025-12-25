package com.xdp.po.repository;

import com.xdp.po.model.EntityMapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EntityMappingsRepo extends JpaRepository<EntityMapping, Long> {

    /**
     * Tìm mapping theo source
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType")
    List<EntityMapping> findBySource(@Param("companyId") Long companyId,
                                     @Param("sourceId") Long sourceId,
                                     @Param("sourceType") String sourceType);

    /**
     * Tìm mapping theo target
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.targetId = :targetId AND em.targetType = :targetType")
    List<EntityMapping> findByTarget(@Param("companyId") Long companyId,
                                     @Param("targetId") Long targetId,
                                     @Param("targetType") String targetType);

    /**
     * Tìm mapping cụ thể giữa source và target
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType " +
            "AND em.targetId = :targetId AND em.targetType = :targetType")
    Optional<EntityMapping> findBySourceAndTarget(@Param("companyId") Long companyId,
                                                  @Param("sourceId") Long sourceId,
                                                  @Param("sourceType") String sourceType,
                                                  @Param("targetId") Long targetId,
                                                  @Param("targetType") String targetType);

    /**
     * Tìm mapping với relationType
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType " +
            "AND em.relationType = :relationType")
    List<EntityMapping> findBySourceAndRelationType(@Param("companyId") Long companyId,
                                                    @Param("sourceId") Long sourceId,
                                                    @Param("sourceType") String sourceType,
                                                    @Param("relationType") String relationType);

    /**
     * Tìm tất cả mapping theo sourceIds
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId IN :sourceIds AND em.sourceType = :sourceType")
    List<EntityMapping> findBySourceIds(@Param("companyId") Long companyId,
                                        @Param("sourceIds") List<Long> sourceIds,
                                        @Param("sourceType") String sourceType);

    /**
     * Tìm tất cả mapping theo targetIds
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.targetId IN :targetIds AND em.targetType = :targetType")
    List<EntityMapping> findByTargetIds(@Param("companyId") Long companyId,
                                        @Param("targetIds") List<Long> targetIds,
                                        @Param("targetType") String targetType);

    /**
     * Kiểm tra mapping đã tồn tại
     */
    @Query("SELECT COUNT(em) > 0 FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType " +
            "AND em.targetId = :targetId AND em.targetType = :targetType")
    boolean existsBySourceAndTarget(@Param("companyId") Long companyId,
                                      @Param("sourceId") Long sourceId,
                                      @Param("sourceType") String sourceType,
                                      @Param("targetId") Long targetId,
                                      @Param("targetType") String targetType);

    /**
     * Xóa mapping theo source
     */
    @Modifying
    @Query("DELETE FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType and em.targetType = :targetType")
    void deleteBySource(@Param("companyId") Long companyId,
                        @Param("sourceId") Long sourceId,
                        @Param("sourceType") String sourceType,
                        @Param("targetType") String targetType);

    /**
     * Xóa mapping theo target
     */
    @Modifying
    @Query("DELETE FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.targetId = :targetId AND em.targetType = :targetType")
    void deleteByTarget(@Param("companyId") Long companyId,
                        @Param("targetId") Long targetId,
                        @Param("targetType") String targetType);

    /**
     * Xóa mapping cụ thể
     */
    @Modifying
    @Query("DELETE FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND em.sourceId = :sourceId AND em.sourceType = :sourceType " +
            "AND em.targetId = :targetId AND em.targetType = :targetType")
    void deleteBySourceAndTarget(@Param("companyId") Long companyId,
                                   @Param("sourceId") Long sourceId,
                                   @Param("sourceType") String sourceType,
                                   @Param("targetId") Long targetId,
                                   @Param("targetType") String targetType);

    /**
     * Lấy danh sách mapping với phân trang
     */
    @Query("SELECT em FROM EntityMapping em WHERE em.companyId = :companyId " +
            "AND (:sourceType IS NULL OR em.sourceType = :sourceType) " +
            "AND (:targetType IS NULL OR em.targetType = :targetType)")
    Page<EntityMapping> findAllByCompanyId(@Param("companyId") Long companyId,
                                           @Param("sourceType") String sourceType,
                                           @Param("targetType") String targetType,
                                           Pageable pageable);

    /**
     * Tìm mapping theo ID
     */
    Optional<EntityMapping> findByCompanyIdAndId(Long companyId, Long id);
}

