package com.listajuegos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Cliente HTTP compartido para las APIs externas, con timeouts explícitos
 * para que un proveedor lento nunca bloquee indefinidamente un hilo.
 */
@Configuration
public class HttpClientConfig {

    @Bean
    public RestClient.Builder externalRestClientBuilder() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultHeader("User-Agent", "ListaJuegos/2.0 (+self-hosted game library)");
    }
}
