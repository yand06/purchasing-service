package com.laawe.purchasing.purchasing.util;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseOrderAccessTest {

    @Test
    void fromAuthenticationExtractsNameAndNormalizedRoles() {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "user-1", null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        PurchaseOrderAccess access = PurchaseOrderAccess.from(authentication);

        assertEquals("user-1", access.username());
        assertTrue(access.roles().contains("USER"));
        assertFalse(access.isPrivileged());
    }

    @Test
    void adminRoleIsPrivileged() {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "admin-1", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        assertTrue(PurchaseOrderAccess.from(authentication).isPrivileged());
    }

    @Test
    void superuserRoleIsPrivileged() {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "root-1", null, List.of(new SimpleGrantedAuthority("ROLE_SUPERUSER")));

        assertTrue(PurchaseOrderAccess.from(authentication).isPrivileged());
    }

    @Test
    void nullAuthenticationYieldsUnprivilegedAccess() {
        PurchaseOrderAccess access = PurchaseOrderAccess.from(null);

        assertFalse(access.isPrivileged());
        assertTrue(access.roles().isEmpty());
    }

    @Test
    void lowerCaseRoleHeaderIsNormalized() {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "admin-1", null, List.of(new SimpleGrantedAuthority("ROLE_admin")));

        assertTrue(PurchaseOrderAccess.from(authentication).isPrivileged());
    }
}
