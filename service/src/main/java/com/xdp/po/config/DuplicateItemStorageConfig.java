package com.xdp.po.config;

import com.xdp.po.utils.DuplicateItemStorageValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Đồng bộ cờ cấu hình bật/tắt kiểm tra trùng hàng hóa cùng Nhà máy, Kho, Vị trí
 * từ Spring properties/environment vào {@link DuplicateItemStorageValidator}.
 */
@Slf4j
@Component
public class DuplicateItemStorageConfig {

    public DuplicateItemStorageConfig(
            @Value("${nspace.validation.duplicate-item-storage.enabled:false}") boolean enabled
    ) {
        DuplicateItemStorageValidator.setEnabled(enabled);
        log.info("Duplicate item-storage validation enabled={}", enabled);
    }
}
