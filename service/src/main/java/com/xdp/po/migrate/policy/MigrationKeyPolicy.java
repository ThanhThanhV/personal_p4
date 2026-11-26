package com.xdp.po.migrate.policy;

import java.util.Set;

/**
 * Dùng cùng ba khóa migration đang có ở Kho.
 */
public final class MigrationKeyPolicy {
    private static final Set<String> ALLOWED_KEYS = Set.of("vip.hieuboy", "hieuboy", "zimji");

    private MigrationKeyPolicy() {
    }

    public static boolean isAllowed(String key) {
        return key != null && ALLOWED_KEYS.contains(key.trim());
    }
}
