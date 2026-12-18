package com.laawe.purchasing.purchasing.util;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;

public record PurchaseOrderAccess(String username, Set<String> roles) {

    public static PurchaseOrderAccess from(Authentication authentication) {
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .map(role -> role.startsWith("ROLE_") ? role.substring(5) : role)
                .collect(Collectors.toSet());
        return new PurchaseOrderAccess(authentication.getName(), roles);
    }

    public boolean isPrivileged() {
        return roles.contains("ADMIN") || roles.contains("SUPERUSER");
    }
}
