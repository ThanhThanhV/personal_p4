package com.xdp.po.service;

import com.xdp.po.dto.response.ItemUsageResponse;
import com.xdp.po.repository.ItemUsageRepository;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ItemUsageOpenApiTest {

    @Test
    void batchSchemaKeepsEnvelopeAndMapsItemCodesToSevenRequiredBooleans() {
        Map<String, Schema> schemas = ModelConverters.getInstance().readAll(ItemUsageResponse.class);
        Schema<?> envelope = schemas.get("ItemUsageBatchResponse");
        assertThat(envelope.getProperties()).containsKeys("code", "message", "data");
        Schema<?> data = (Schema<?>) envelope.getProperties().get("data");
        assertThat(data.getAdditionalProperties()).isInstanceOf(Schema.class);
        assertThat(((Schema<?>) data.getAdditionalProperties()).get$ref()).endsWith("/ItemUsageFlags");
        Schema<?> flags = schemas.get("ItemUsageFlags");
        assertThat(flags.getProperties().keySet()).containsExactlyInAnyOrderElementsOf(ItemUsageRepository.SOURCES);
        assertThat(flags.getRequired()).containsExactlyInAnyOrderElementsOf(ItemUsageRepository.SOURCES);
        for (Object property : flags.getProperties().values()) {
            assertThat(((Schema<?>) property).getType()).isEqualTo("boolean");
        }
    }

    @Test
    void singleSchemaKeepsTheSameFlagsInsideEnvelope() {
        Map<String, Schema> schemas = ModelConverters.getInstance().readAll(ItemUsageResponse.Single.class);
        Schema<?> data = (Schema<?>) schemas.get("ItemUsageSingleResponse").getProperties().get("data");
        assertThat(data.get$ref()).endsWith("/ItemUsageFlags");
    }
}
