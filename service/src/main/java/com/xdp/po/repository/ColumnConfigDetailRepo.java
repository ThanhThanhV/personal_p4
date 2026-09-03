package com.xdp.po.repository;

import com.xdp.po.model.ColumnConfigDetail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ColumnConfigDetailRepo extends JpaRepository<ColumnConfigDetail, Long> {

    /**
     * Toàn bộ cột (cả đang ẩn) - dùng cho update, để tái sử dụng đúng dòng theo columnName.
     */
    List<ColumnConfigDetail> findAllByCompanyIdAndColumnConfigIdOrderByColumnOrderAsc(
            Long companyId, Long columnConfigId);

    /**
     * Chỉ cột đang hiện - dùng khi FE đọc cấu hình mà không cần includeHidden.
     */
    List<ColumnConfigDetail> findAllByCompanyIdAndColumnConfigIdAndStatusOrderByColumnOrderAsc(
            Long companyId, Long columnConfigId, Integer status);
}
