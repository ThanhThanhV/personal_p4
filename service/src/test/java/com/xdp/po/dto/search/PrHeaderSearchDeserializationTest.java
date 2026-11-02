package com.xdp.po.dto.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PrHeaderSearchDeserializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void trimsDocumentTypesWhenReceivingReferenceSearchPayload() throws Exception {
        PrHeaderSearch search = objectMapper.readValue("""
                {
                  "types": [" PO001", "PO001 ", "\\tPO002\\t"],
                  "purOrgId": 691655135529216,
                  "purGroupId": 691655254227200,
                  "remainingStock": true
                }
                """, PrHeaderSearch.class);

        assertThat(search.getTypes()).containsExactlyInAnyOrder("PO001", "PO002");
        assertThat(search.getPurOrgId()).isEqualTo(691655135529216L);
        assertThat(search.getPurGroupId()).isEqualTo(691655254227200L);
        assertThat(search.isRemainingStock()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"types\": null}", "{\"types\": []}"})
    void preservesDefaultTypeFilterWhenTypesAreNotProvided(String payload) throws Exception {
        PrHeaderSearch search = objectMapper.readValue(payload, PrHeaderSearch.class);

        assertThat(search.getTypes()).containsExactly("#");
    }
}
