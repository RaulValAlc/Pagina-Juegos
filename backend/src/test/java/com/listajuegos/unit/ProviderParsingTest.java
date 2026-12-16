package com.listajuegos.unit;

import com.listajuegos.config.AppProperties;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.enums.StoreType;
import com.listajuegos.service.pricing.provider.GgDealsPriceProvider;
import com.listajuegos.service.pricing.provider.ItadPriceProvider;
import com.listajuegos.service.pricing.provider.ProviderResult;
import com.listajuegos.service.pricing.provider.SteamPriceProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Comprueba el parseo de cada proveedor con respuestas reales o con los ejemplos de su
 * documentación oficial. No se hacen llamadas de red.
 */
class ProviderParsingTest {

    private static AppProperties props(boolean steam, String itadKey, String ggKey) {
        var prices = new AppProperties.Prices("ES", "EUR", 360, 5, false, "0 0 * * * *", 10,
                new AppProperties.Steam(steam), new AppProperties.Itad(itadKey), new AppProperties.Ggdeals(ggKey, "es"));
        return new AppProperties(null, null, null, null, prices);
    }

    private static CatalogGame game(Integer steamAppId) {
        return CatalogGame.builder().id(1L).name("Portal 2").steamAppId(steamAppId).build();
    }

    @Test
    void steamParsesRealAppDetailsResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        // Respuesta real capturada de store.steampowered.com/api/appdetails?appids=620&cc=es&filters=price_overview
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/appdetails?appids=620&cc=es&filters=price_overview")))
                .andRespond(withSuccess("""
                        {"620":{"success":true,"data":{"price_overview":{"currency":"EUR","initial":969,"final":969,
                        "discount_percent":0,"initial_formatted":"","final_formatted":"9,69€"}}}}""", MediaType.APPLICATION_JSON));

        ProviderResult result = new SteamPriceProvider(props(true, "", ""), builder).fetch(game(620));

        assertThat(result.success()).isTrue();
        assertThat(result.offers()).hasSize(1);
        var offer = result.offers().get(0);
        assertThat(offer.price()).isEqualByComparingTo("9.69");
        assertThat(offer.regularPrice()).isEqualByComparingTo("9.69");
        assertThat(offer.currency()).isEqualTo("EUR");
        assertThat(offer.storeType()).isEqualTo(StoreType.OFFICIAL);
        assertThat(offer.url()).isEqualTo("https://store.steampowered.com/app/620/");
        server.verify();
    }

    @Test
    void steamFreeGameHasNoOffer() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"570\":{\"success\":true,\"data\":[]}}", MediaType.APPLICATION_JSON));
        ProviderResult result = new SteamPriceProvider(props(true, "", ""), builder).fetch(game(570));
        assertThat(result.success()).isTrue();
        assertThat(result.offers()).isEmpty();
    }

    @Test
    void steamServerErrorIsIsolated() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(HttpMethod.GET)).andRespond(withStatus(org.springframework.http.HttpStatus.BAD_GATEWAY));
        ProviderResult result = new SteamPriceProvider(props(true, "", ""), builder).fetch(game(620));
        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("502");
    }

    @Test
    void itadParsesOfficialSpecExamples() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String gid = "018d937f-012f-73b8-ab2c-898516969e6a";
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/games/lookup/v1?appid=620")))
                .andExpect(header("ITAD-API-Key", "k"))
                .andRespond(withSuccess("{\"found\":true,\"game\":{\"id\":\"" + gid + "\",\"slug\":\"portal-2\",\"title\":\"Portal 2\",\"type\":\"game\",\"mature\":false}}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/games/prices/v3?country=ES&capacity=0")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("[\"" + gid + "\"]"))
                .andRespond(withSuccess("""
                        [{"id":"%s","historyLow":{"all":{"amount":0.99,"amountInt":99,"currency":"EUR"},
                          "y1":{"amount":0.99,"amountInt":99,"currency":"EUR"},"m3":{"amount":9.99,"amountInt":999,"currency":"EUR"}},
                          "deals":[
                           {"shop":{"id":61,"name":"Steam"},"price":{"amount":9.99,"amountInt":999,"currency":"EUR"},
                            "regular":{"amount":9.99,"amountInt":999,"currency":"EUR"},"cut":0,"voucher":null,
                            "storeLow":{"amount":0.99,"amountInt":99,"currency":"EUR"},"flag":null,"drm":[],
                            "platforms":[{"id":1,"name":"Windows"}],"timestamp":"2024-02-11T01:47:46+01:00","expiry":null,
                            "url":"https://next.isthereanydeal.com/link/a/"},
                           {"shop":{"id":6,"name":"Fanatical"},"price":{"amount":7.49,"amountInt":749,"currency":"EUR"},
                            "regular":{"amount":9.99,"amountInt":999,"currency":"EUR"},"cut":25,"voucher":"PORTAL5",
                            "storeLow":{"amount":1.99,"amountInt":199,"currency":"EUR"},"flag":null,"drm":[{"id":61,"name":"Steam"}],
                            "platforms":[],"timestamp":"2024-02-11T01:47:46+01:00","expiry":null,
                            "url":"https://next.isthereanydeal.com/link/b/"}]}]""".formatted(gid), MediaType.APPLICATION_JSON));
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/games/history/v2?id=" + gid)))
                .andRespond(withSuccess("""
                        [{"timestamp":"2022-12-27T11:21:08+01:00","shop":{"id":61,"name":"Steam"},
                          "deal":{"price":{"amount":9.99,"amountInt":999,"currency":"EUR"},
                                  "regular":{"amount":39.99,"amountInt":3999,"currency":"EUR"},"cut":75}}]""",
                        MediaType.APPLICATION_JSON));

        ProviderResult result = new ItadPriceProvider(props(true, "k", ""), builder).fetch(game(620));

        assertThat(result.success()).isTrue();
        assertThat(result.itadId()).isEqualTo(gid);
        // La oferta de Steam se omite porque SteamPriceProvider ya la consulta directamente.
        assertThat(result.offers()).hasSize(1);
        var fanatical = result.offers().get(0);
        assertThat(fanatical.storeKey()).isEqualTo("itad:6");
        assertThat(fanatical.price()).isEqualByComparingTo("7.49");
        assertThat(fanatical.discountPercent()).isEqualTo(25);
        assertThat(fanatical.activation()).isEqualTo("Steam");
        assertThat(fanatical.voucher()).isEqualTo("PORTAL5");
        assertThat(fanatical.url()).isEqualTo("https://next.isthereanydeal.com/link/b/");
        assertThat(result.globalLow().price()).isEqualByComparingTo("0.99");
        assertThat(result.history()).hasSize(1);
        assertThat(result.history().get(0).storeKey()).isEqualTo("steam");
        assertThat(result.history().get(0).recordedAt().getHour()).isEqualTo(10); // normalizado a UTC
        server.verify();
    }

    @Test
    void itadNotFound() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(HttpMethod.GET)).andRespond(withSuccess("{\"found\":false}", MediaType.APPLICATION_JSON));
        ProviderResult result = new ItadPriceProvider(props(true, "k", ""), builder).fetch(game(null));
        assertThat(result.success()).isTrue();
        assertThat(result.offers()).isEmpty();
    }

    @Test
    void ggDealsParsesKeyshopAggregate() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/prices/by-steam-app-id/?ids=620&key=g&region=es")))
                .andRespond(withSuccess("""
                        {"success":true,"data":{"620":{"title":"Portal 2","url":"https://gg.deals/game/portal-2/",
                          "prices":{"currentRetail":"9.69","currentKeyshops":"1.85","historicalRetail":"0.99",
                                    "historicalKeyshops":"0.75","currency":"EUR"}}}}""", MediaType.APPLICATION_JSON));

        ProviderResult result = new GgDealsPriceProvider(props(true, "", "g"), builder).fetch(game(620));

        assertThat(result.success()).isTrue();
        List<?> offers = result.offers();
        assertThat(offers).hasSize(2); // keyshops + retail (ITAD no configurado)
        var keyshop = result.offers().get(0);
        assertThat(keyshop.storeType()).isEqualTo(StoreType.KEYSHOP);
        assertThat(keyshop.price()).isEqualByComparingTo("1.85");
        assertThat(keyshop.storeLowPrice()).isEqualByComparingTo("0.75");
        assertThat(keyshop.feesNote()).isNotBlank();
        assertThat(result.globalLow().price()).isEqualByComparingTo("0.99");
    }

    @Test
    void ggDealsUnknownGame() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"success\":true,\"data\":{\"620\":null}}", MediaType.APPLICATION_JSON));
        ProviderResult result = new GgDealsPriceProvider(props(true, "k", "g"), builder).fetch(game(620));
        assertThat(result.success()).isTrue();
        assertThat(result.offers()).isEmpty();
    }
}
