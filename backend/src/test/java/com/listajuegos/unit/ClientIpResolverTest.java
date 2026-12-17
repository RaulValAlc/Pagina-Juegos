package com.listajuegos.unit;

import com.listajuegos.config.AppProperties;
import com.listajuegos.security.ClientIpResolver;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClientIpResolverTest {

    private static final String SECRET = "secreto-compartido-con-netlify-de-prueba-123456";

    private static ClientIpResolver resolver(String secret) {
        return resolver(secret, true);
    }

    private static ClientIpResolver resolver(String secret, boolean trustRealIp) {
        var auth = new AppProperties.Auth("lj_session", true, 8, 15, 10, secret, trustRealIp);
        return new ClientIpResolver(new AppProperties(null, auth, null, null, null));
    }

    /** Firma con el mismo formato que el proxy firmado de Netlify: JWS HS256 con iss=netlify. */
    private static String netlifySignature(String secret, String issuer) {
        return Jwts.builder()
                .issuer(issuer)
                .claim("site_url", "https://paginajuegos.netlify.app")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    private static MockHttpServletRequest request(String sign, String netlifyIp) {
        var req = new MockHttpServletRequest();
        req.setRemoteAddr("172.18.0.5");
        req.addHeader("X-Real-IP", "3.3.3.3"); // IP de Netlify vista por nginx
        if (sign != null) req.addHeader("X-Nf-Sign", sign);
        if (netlifyIp != null) req.addHeader("X-Nf-Client-Connection-Ip", netlifyIp);
        return req;
    }

    @Test
    void signedNetlifyRequestUsesRealClientIp() {
        assertThat(resolver(SECRET).resolve(request(netlifySignature(SECRET, "netlify"), "81.0.0.7")))
                .isEqualTo("81.0.0.7");
    }

    @Test
    void forgedOrMissingSignatureIsIgnored() {
        var r = resolver(SECRET);
        assertThat(r.resolve(request(null, "81.0.0.7"))).isEqualTo("3.3.3.3");
        assertThat(r.resolve(request("no-es-un-jwt", "81.0.0.7"))).isEqualTo("3.3.3.3");
        String otherSecret = "otro-secreto-distinto-de-al-menos-32-caracteres!";
        assertThat(r.resolve(request(netlifySignature(otherSecret, "netlify"), "81.0.0.7"))).isEqualTo("3.3.3.3");
        assertThat(r.resolve(request(netlifySignature(SECRET, "otro"), "81.0.0.7"))).isEqualTo("3.3.3.3");
        assertThat(r.resolve(request(netlifySignature(SECRET, "netlify"), "no es una ip"))).isEqualTo("3.3.3.3");
    }

    @Test
    void withoutSecretNetlifyHeadersAreNeverTrusted() {
        assertThat(resolver(null).resolve(request(netlifySignature(SECRET, "netlify"), "81.0.0.7")))
                .isEqualTo("3.3.3.3");
        var direct = new MockHttpServletRequest();
        direct.setRemoteAddr("10.0.0.9");
        assertThat(resolver("").resolve(direct)).isEqualTo("10.0.0.9");
    }

    @Test
    void withoutNginxTheRealIpHeaderCanBeDisabled() {
        var r = resolver(SECRET, false);
        assertThat(r.resolve(request(null, null))).isEqualTo("172.18.0.5");
        assertThat(r.resolve(request(netlifySignature(SECRET, "netlify"), "81.0.0.7"))).isEqualTo("81.0.0.7");
    }

    @Test
    void shortSecretIsRejectedAtStartup() {
        assertThatThrownBy(() -> resolver("corto")).isInstanceOf(IllegalStateException.class);
    }
}
