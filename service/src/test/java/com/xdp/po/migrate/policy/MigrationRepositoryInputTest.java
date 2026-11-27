package com.xdp.po.migrate.policy;

import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.RefUsageRepo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Các default method chặn IN rỗng/null trước khi Spring Data tạo JPQL.
 */
class MigrationRepositoryInputTest {
    private final RefUsageRepo usages = mock(RefUsageRepo.class, CALLS_REAL_METHODS);
    private final GrTransactionRepo lines = mock(GrTransactionRepo.class, CALLS_REAL_METHODS);

    @Test
    void missingCodesNeverCallTheUsageQuery() {
        assertThat(usages.migrationGrUsages(137L, null, Set.of(10L))).isEmpty();
        assertThat(usages.migrationGrUsages(137L, Set.of(), Set.of())).isEmpty();
        verify(usages, never()).queryMigrationGrUsages(anyLong(), anySet(), anySet());
    }

    @Test
    void codeOnlyLookupStillChecksReferencesWhenGrHasNoLines() {
        when(usages.queryMigrationGrUsages(137L, Set.of("GR-1"), Set.of(-1L))).thenReturn(List.of());
        assertThat(usages.migrationGrUsages(137L, Set.of("GR-1"), null)).isEmpty();
        assertThat(usages.migrationGrUsages(137L, Set.of("GR-1"), Set.of())).isEmpty();
        verify(usages, times(2)).queryMigrationGrUsages(137L, Set.of("GR-1"), Set.of(-1L));
    }

    @Test
    void invalidTenantOrEmptyHeadersNeverCallLineQuery() {
        assertThat(lines.findByCompanyIdAndHeaderIdIn(137L, null)).isEmpty();
        assertThat(lines.findByCompanyIdAndHeaderIdIn(137L, Set.of())).isEmpty();
        assertThat(lines.findByCompanyIdAndHeaderIdIn(0L, Set.of(10L))).isEmpty();
        verify(lines, never()).queryMigrationLines(anyLong(), anySet());
    }
}
