package com.xdp.po.repository.custom;

public interface XDPBaseSqlProvider {

    StringBuilder getInsertSql();

    StringBuilder getUpdateSql();

    StringBuilder getDeleteSql();

    StringBuilder getDeleteOtherSql();

    // Chỉ bật khi UPDATE có điều kiện version và mỗi dòng bắt buộc cập nhật đúng một bản ghi.
    default boolean requiresOptimisticUpdate() {
        return false;
    }

    default int getBatchSize() {
        return 3500; // Mac dinh
    }

}