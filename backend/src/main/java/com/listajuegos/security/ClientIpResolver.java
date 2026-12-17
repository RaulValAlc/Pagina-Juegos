package com.listajuegos.security;

import com.listajuegos.config.AppProperties;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * IP del cliente, usada por los límites de registro e inicio de sesión.
 * <ul>
 *   <li>Por defecto se usa X-Real-IP, que pone nuestro nginx (el backend no se expone directamente).
 *       Sin ese nginx delante (p. ej. Render) se desactiva con TRUST_REAL_IP_HEADER=false.</li>
 *   <li>Si el frontend está en Netlify, las peticiones llegan a través de su proxy y nginx solo ve la IP de
 *       Netlify. En ese caso Netlify indica la IP real en {@code X-Nf-Client-Connection-Ip}, pero esa cabecera
 *       solo se acepta si la petición trae una firma {@code X-Nf-Sign} válida (proxy firmado de Netlify con
 *       el secreto compartido NETLIFY_PROXY_SECRET). Sin firma válida se ignora, para que nadie pueda
 *       falsificar su IP llamando directamente al servidor.</li>
 * </ul>
 */
@Slf4j
@Component
public class ClientIpResolver {

    static final String SIGN_HEADER = "X-Nf-Sign";
    static final String NETLIFY_IP_HEADER = "X-Nf-Client-Connection-Ip";

    private final SecretKey netlifyKey;
    private final boolean trustRealIpHeader;

    public ClientIpResolver(AppProperties properties) {
        String secret = properties.auth() == null ? null : properties.auth().netlifyProxySecret();
        this.trustRealIpHeader = properties.auth() == null || properties.auth().trustRealIpHeader();
        if (!StringUtils.hasText(secret)) {
            this.netlifyKey = null;
        } else {
            byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("NETLIFY_PROXY_SECRET debe tener al menos 32 caracteres");
            }
            this.netlifyKey = Keys.hmacShaKeyFor(bytes);
        }
    }

    public String resolve(HttpServletRequest request) {
        if (netlifyKey != null && signedByNetlify(request.getHeader(SIGN_HEADER))) {
            String clientIp = request.getHeader(NETLIFY_IP_HEADER);
            if (validIp(clientIp)) {
                return clientIp.trim();
            }
        }
        String realIp = trustRealIpHeader ? request.getHeader("X-Real-IP") : null;
        if (validIp(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private boolean signedByNetlify(String token) {
        if (!StringUtils.hasText(token)) {
            return false;
        }
        try {
            Jwts.parser().verifyWith(netlifyKey).requireIssuer("netlify").build().parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Firma X-Nf-Sign no válida: {}", e.getMessage());
            return false;
        }
    }

    private static boolean validIp(String value) {
        return StringUtils.hasText(value) && value.length() <= 64 && value.trim().matches("[0-9A-Fa-f:.]+");
    }
}
