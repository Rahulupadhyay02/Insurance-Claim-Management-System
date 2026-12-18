package com.rahul.insurance.security;

import com.rahul.insurance.exception.ApiException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;

/**
 * Helper for "who is calling?" and object-level access checks.
 *
 * Role checks (@PreAuthorize) decide WHAT kind of action a user may do.
 * These checks decide WHICH records they may touch: a customer may only
 * see their own policies and claims (fixes OWASP A01 - Broken Access Control / IDOR).
 */
@Component
public class CurrentUser {

    public Optional<AuthUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public AuthUser get() {
        return find().orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in"));
    }

    /**
     * Staff may access any customer's data; a customer only their own.
     * We answer "not found" instead of "forbidden" so an attacker cannot
     * learn which ids exist by guessing them.
     */
    public void checkCanAccessCustomer(Long ownerCustomerId, String resource, Long resourceId) {
        AuthUser user = get();
        if (user.isStaff()) return;
        if (user.customerId() == null || !Objects.equals(user.customerId(), ownerCustomerId)) {
            throw new ResourceNotFoundException(resource, resourceId);
        }
    }
}
