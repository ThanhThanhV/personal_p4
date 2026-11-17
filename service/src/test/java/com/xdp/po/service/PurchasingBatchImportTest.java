package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.cache.PurTypeCacheService;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.po.integration.PurchasingCategoryPublisher;
import com.xdp.po.model.PurType;
import com.xdp.po.repository.PurTypeRepo;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PurchasingBatchImportTest {

    @Test
    void loadsAllCodesOnceAndWritesTheImportInOneBatch() throws Exception {
        PurTypeRepo repository = mock(PurTypeRepo.class);
        PurTypeService service = new PurTypeService();
        ReflectionTestUtils.setField(service, "repo", repository);
        ReflectionTestUtils.setField(service, "cacheService", mock(PurTypeCacheService.class));
        ReflectionTestUtils.setField(service, "categoryPublisher", mock(PurchasingCategoryPublisher.class));
        when(repository.getTypeByCodes(137L, Set.of("A", "B"))).thenReturn(Stream.empty());

        Map<String, Object> result = service.importList(RequestContext.of(137L, "tester"), false, List.of(
                PurTypeDTO.builder().code("A").name("Loại A").build(),
                PurTypeDTO.builder().code("B").name("Loại B").build()));

        assertThat(result).containsEntry("created", 2).containsEntry("errors", List.of());
        verify(repository).getTypeByCodes(137L, Set.of("A", "B"));
        verify(repository).saveAll(any());
        verify(repository, never()).save(any(PurType.class));
        verify(repository, never()).findByCompanyIdAndCode(any(), any());
    }
}
