package com.laawe.purchasing.purchasing.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.laawe.purchasing.purchasing.constant.AppConstant.*;

public class HeaderAuthenticationFilter extends OncePerRequestFilter {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final String IPV4_MAPPED_PREFIX = "::ffff:";

    private final List<String> trustedProxyAddresses;

    public HeaderAuthenticationFilter(
            @Value("${security.trusted-proxy-addresses}") List<String> trustedProxyAddresses
    ) {
        this.trustedProxyAddresses = trustedProxyAddresses == null
                ? List.of()
                : trustedProxyAddresses.stream().map(HeaderAuthenticationFilter::normalize).toList();
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        if (!trustedProxyAddresses.contains(normalize(request.getRemoteAddr()))) {
            filterChain.doFilter(request, response);
            return;
        }

        String userId = request.getHeader(HEADER_X_USER_ID);
        if (StringUtils.hasText(userId) && SecurityContextHolder.getContext().getAuthentication() == null) {
            String userRoles = request.getHeader(HEADER_X_USER_ROLES);
            List<SimpleGrantedAuthority> authorities = StringUtils.hasText(userRoles)
                    ? Arrays.stream(userRoles.split(","))
                            .map(String::trim)
                            .filter(StringUtils::hasText)
                            .map(role -> role.startsWith(ROLE_PREFIX) ? role.substring(ROLE_PREFIX.length()) : role)
                            .map(role -> ROLE_PREFIX + role.toUpperCase(Locale.ROOT))
                            .map(SimpleGrantedAuthority::new)
                            .toList()
                    : List.of();

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private static String normalize(String address) {
        if (address == null) {
            return "";
        }
        String normalized = address.trim();
        String lowerCase = normalized.toLowerCase(Locale.ROOT);
        if (lowerCase.startsWith(IPV4_MAPPED_PREFIX)) {
            normalized = normalized.substring(IPV4_MAPPED_PREFIX.length());
        }
        return normalized.toLowerCase(Locale.ROOT);
    }
}
