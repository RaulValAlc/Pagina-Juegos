package com.listajuegos.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.listajuegos.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Autentica cada petición a partir del JWT (cabecera Authorization o cookie HttpOnly).
 * Cuando el token llega por cookie, las peticiones que modifican datos deben incluir la
 * cabecera X-Requested-With: un formulario de otro sitio no puede enviarla sin pasar
 * por CORS, lo que bloquea ataques CSRF.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> SAFE_METHODS = Set.of(
            HttpMethod.GET.name(), HttpMethod.HEAD.name(), HttpMethod.OPTIONS.name());

    private final JwtTokenProvider jwtTokenProvider;
    private final AuthCookieService authCookieService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        boolean fromHeader = StringUtils.hasText(header) && header.startsWith("Bearer ");
        Optional<String> token = fromHeader
                ? Optional.of(header.substring(7).trim())
                : authCookieService.read(request);

        if (token.isPresent()) {
            if (!fromHeader && !SAFE_METHODS.contains(request.getMethod())
                    && !StringUtils.hasText(request.getHeader("X-Requested-With"))) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                objectMapper.writeValue(response.getOutputStream(),
                        ApiError.of(403, "Petición rechazada (falta la cabecera X-Requested-With)"));
                return;
            }
            jwtTokenProvider.parse(token.get()).ifPresent(user -> {
                var auth = new UsernamePasswordAuthenticationToken(user, null, List.of());
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }

        filterChain.doFilter(request, response);
    }
}
