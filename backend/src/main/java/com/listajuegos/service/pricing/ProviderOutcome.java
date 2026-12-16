package com.listajuegos.service.pricing;

import com.listajuegos.service.pricing.provider.PriceProvider;
import com.listajuegos.service.pricing.provider.ProviderResult;

public record ProviderOutcome(PriceProvider provider, ProviderResult result) {
}
