package com.rahul.insurance.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Client IP for audit logs and rate limiting.
 * Behind a proxy, set server.forward-headers-strategy=framework so Spring
 * fills in the real IP from trusted X-Forwarded-For headers.
 */
public final class ClientIp {

    private ClientIp() {}

    public static String current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return of(attrs.getRequest());
        }
        return null;
    }

    public static String of(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
