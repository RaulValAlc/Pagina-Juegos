package com.listajuegos.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

/**
 * IP del cliente. El backend no se expone públicamente: solo recibe tráfico de nginx,
 * que sobrescribe X-Real-IP con la IP real, por lo que la cabecera es de confianza.
 */
public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (StringUtils.hasText(realIp) && realIp.length() <= 64) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
