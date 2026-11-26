package com.xdp.po.service.support;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ItemExchangeConversionEngineTest {

    @Test
    void sameUnitReturnsIdenticalQuantityWithoutCalculation() {
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA").build();
        BigDecimal result = ItemExchangeConversionEngine.convert("EA", "EA", new BigDecimal("123.45"), item);
        assertThat(result).isEqualByComparingTo("123.45");
    }

    @Test
    void directConversionUsesConfiguredRate() {
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(new BigDecimal("10")).build()
                )).build();

        BigDecimal converted = ItemExchangeConversionEngine.convert("BOX", "EA", new BigDecimal("5"), item);
        assertThat(converted).isEqualByComparingTo("50");

        BigDecimal factor = ItemExchangeConversionEngine.findConversionFactor(item, "BOX", "EA");
        assertThat(factor).isEqualByComparingTo("10");
    }

    @Test
    void reverseConversionInvertsRateWithHighPrecision() {
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(new BigDecimal("10")).build()
                )).build();

        BigDecimal converted = ItemExchangeConversionEngine.convert("EA", "BOX", new BigDecimal("25"), item);
        assertThat(converted).isEqualByComparingTo("2.5");

        BigDecimal factor = ItemExchangeConversionEngine.findConversionFactor(item, "EA", "BOX");
        assertThat(factor).isEqualByComparingTo("0.1");
    }

    @Test
    void multiHopPathFindsShortestRouteAcrossMultipleUnits() {
        // 1 PALLET = 10 BOX, 1 BOX = 20 PACK, 1 PACK = 5 EA
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("PALLET").toUnit("BOX").rate(new BigDecimal("10")).build(),
                        ItemExchangeDTO.builder().fromUnit("BOX").toUnit("PACK").rate(new BigDecimal("20")).build(),
                        ItemExchangeDTO.builder().fromUnit("PACK").toUnit("EA").rate(new BigDecimal("5")).build()
                )).build();

        // 1 PALLET = 10 * 20 * 5 = 1000 EA
        BigDecimal ea = ItemExchangeConversionEngine.convert("PALLET", "EA", new BigDecimal("2"), item);
        assertThat(ea).isEqualByComparingTo("2000");

        // 1000 EA = 1 PALLET
        BigDecimal pallet = ItemExchangeConversionEngine.convert("EA", "PALLET", new BigDecimal("1500"), item);
        assertThat(pallet).isEqualByComparingTo("1.5");
    }

    @Test
    void cycleInGraphDoesNotCauseInfiniteLoop() {
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("A").toUnit("B").rate(new BigDecimal("2")).build(),
                        ItemExchangeDTO.builder().fromUnit("B").toUnit("C").rate(new BigDecimal("3")).build(),
                        ItemExchangeDTO.builder().fromUnit("C").toUnit("A").rate(new BigDecimal("0.166666666666667")).build()
                )).build();

        BigDecimal factor = ItemExchangeConversionEngine.findConversionFactor(item, "A", "C");
        assertThat(factor).isEqualByComparingTo("6");
    }

    @Test
    void missingExchangeThrowsBusinessException() {
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM-01").name("Vật tư")
                .unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build()
                )).build();

        assertThatThrownBy(() -> ItemExchangeConversionEngine.findConversionFactor(item, "KG", "EA"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void convertToAllReturnsQuantitiesInAllReachableUnits() {
        ItemDTO item = ItemDTO.builder().id(1L).code("ITEM").unit("EA")
                .exchanges(List.of(
                        ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(new BigDecimal("10")).build(),
                        ItemExchangeDTO.builder().fromUnit("PACK").toUnit("EA").rate(new BigDecimal("2")).build()
                )).build();

        Map<String, BigDecimal> all = ItemExchangeConversionEngine.convertToAll(item, "BOX", new BigDecimal("2"));

        // 2 BOX = 2 BOX, 20 EA, 10 PACK
        assertThat(all.get("BOX")).isEqualByComparingTo("2");
        assertThat(all.get("EA")).isEqualByComparingTo("20");
        assertThat(all.get("PACK")).isEqualByComparingTo("10");

        Map<String, Double> allDouble = ItemExchangeConversionEngine.convertToAll(item, "BOX", 2.0);
        assertThat(allDouble.get("BOX")).isEqualTo(2.0);
        assertThat(allDouble.get("EA")).isEqualTo(20.0);
        assertThat(allDouble.get("PACK")).isEqualTo(10.0);
    }
}
