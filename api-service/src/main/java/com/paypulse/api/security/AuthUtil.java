package com.paypulse.api.security;

import org.springframework.security.core.Authentication;

public final class AuthUtil {
    private AuthUtil() {}

    public static boolean hasRole(Authentication a, String role) {
        return a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_" + role));
    }
    public static boolean isAdmin(Authentication a) { return hasRole(a, "ADMIN"); }
    public static boolean isStaff(Authentication a) { return hasRole(a, "ADMIN") || hasRole(a, "OPS_ENGINEER"); }
}
