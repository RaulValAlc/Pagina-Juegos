package com.listajuegos.integration;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
        "app.prices.cron-token=token-de-prueba-para-el-cron\\n",
        "app.prices.scheduler-enabled=true",
        "app.prices.refresh-cron=-"
})
class PriceCronIntegrationTest extends IntegrationTestBase {

    private static final String URL = "/api/internal/refresh-prices";

    @Test
    void onlyTheRightTokenCanTriggerTheRefresh() throws Exception {
        mvc.perform(post(URL)).andExpect(status().isForbidden());
        mvc.perform(post(URL).header("X-Cron-Token", "otro")).andExpect(status().isForbidden());
        mvc.perform(post(URL).header("X-Cron-Token", "token-de-prueba-para-el-cron"))
                .andExpect(status().isAccepted());
    }
}
