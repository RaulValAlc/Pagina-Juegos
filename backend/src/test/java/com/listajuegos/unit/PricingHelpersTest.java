package com.listajuegos.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.listajuegos.service.external.rawg.RawgClient;
import com.listajuegos.service.pricing.PlatformSupport;
import com.listajuegos.service.pricing.provider.Money;
import com.listajuegos.service.pricing.provider.ProviderThrottle;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class PricingHelpersTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void minorUnitsAreConvertedWithoutFloatingPointErrors() throws Exception {
        assertThat(Money.fromMinorUnits(mapper.readTree("5999"))).isEqualByComparingTo("59.99");
        assertThat(Money.fromMinorUnits(mapper.readTree("969"))).isEqualByComparingTo("9.69");
        assertThat(Money.fromMinorUnits(null)).isNull();
    }

    @Test
    void decimalsAcceptNumbersAndStrings() throws Exception {
        assertThat(Money.fromDecimal(mapper.readTree("12.345"))).isEqualByComparingTo("12.35");
        assertThat(Money.fromDecimal(mapper.readTree("\"7.10\""))).isEqualByComparingTo("7.10");
        assertThat(Money.fromDecimal(mapper.readTree("\"n/a\""))).isNull();
        assertThat(Money.fromDecimal(mapper.readTree("null"))).isNull();
    }

    @Test
    void discountPercent() {
        assertThat(Money.discountPercent(new BigDecimal("15"), new BigDecimal("60"))).isEqualTo(75);
        assertThat(Money.discountPercent(new BigDecimal("60"), new BigDecimal("60"))).isZero();
    }

    @Test
    void extractsSteamAppIdFromStoreUrls() {
        assertThat(RawgClient.extractSteamAppId("https://store.steampowered.com/app/1145360/Hades/")).contains(1145360);
        assertThat(RawgClient.extractSteamAppId("https://www.gog.com/game/hades")).isEmpty();
        assertThat(RawgClient.extractSteamAppId(null)).isEmpty();
    }

    @Test
    void onlyPcPlatformsAreComparable() {
        assertThat(PlatformSupport.isPriceComparable("PC")).isTrue();
        assertThat(PlatformSupport.isPriceComparable("macOS")).isTrue();
        assertThat(PlatformSupport.isPriceComparable(null)).isTrue();
        assertThat(PlatformSupport.isPriceComparable("PlayStation 5")).isFalse();
        assertThat(PlatformSupport.isPriceComparable("Nintendo Switch")).isFalse();
    }

    @Test
    void throttleRejectsWhenWaitWouldBeTooLongAndHonoursCooldown() {
        ProviderThrottle throttle = new ProviderThrottle(Duration.ofSeconds(10));
        assertThat(throttle.acquire(Duration.ZERO)).isTrue();
        assertThat(throttle.acquire(Duration.ofMillis(100))).isFalse();

        ProviderThrottle cooled = new ProviderThrottle(Duration.ZERO);
        cooled.cooldown(Duration.ofMinutes(1));
        assertThat(cooled.acquire(Duration.ofSeconds(1))).isFalse();
        assertThat(ProviderThrottle.retryAfter("30")).isEqualTo(Duration.ofSeconds(30));
        assertThat(ProviderThrottle.retryAfter("garbage")).isEqualTo(Duration.ofSeconds(60));
    }
}
