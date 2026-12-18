package com.rahul.insurance.service;

import com.rahul.insurance.config.AppProperties;
import com.rahul.insurance.dto.*;
import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.entity.User;
import com.rahul.insurance.exception.ApiException;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.repository.CustomerRepository;
import com.rahul.insurance.repository.UserRepository;
import com.rahul.insurance.security.JwtService;
import com.rahul.insurance.security.LoginRateLimiter;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Sign-up and login.
 *
 * Protections:
 *  - Passwords hashed with BCrypt.
 *  - Same error for "no such user" and "wrong password", and the same amount of
 *    work in both cases, so attackers cannot find out which emails exist.
 *  - Rate limit per IP, and the account locks after too many wrong passwords.
 *  - Every attempt, good or bad, goes into the audit log.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final String INVALID = "Invalid email or password";

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginRateLimiter rateLimiter;
    private final AuditService auditService;
    private final AppProperties props;

    /** Hash of a random value, compared against when the email is unknown (equal timing). */
    private String dummyHash;

    @PostConstruct
    void init() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, String ip) {
        checkRateLimit(ip);
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email) || customerRepository.existsByEmail(email)) {
            throw new BusinessException("An account with this email already exists");
        }

        Customer customer = customerRepository.save(Customer.builder()
            .firstName(request.firstName().trim())
            .lastName(request.lastName().trim())
            .email(email)
            .phone(request.phone())
            .address(request.address())
            .build());

        User user = userRepository.save(User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(request.password()))
            .fullName(customer.getFirstName() + " " + customer.getLastName())
            .role(User.Role.CUSTOMER)
            .customer(customer)
            .lastLoginAt(LocalDateTime.now())
            .build());

        auditService.record(email, User.Role.CUSTOMER.name(), "USER_REGISTERED", "User", user.getId(),
            "Customer signed up");
        return issueToken(user);
    }

    /**
     * noRollbackFor: a failed login throws, but the failed-attempt counter
     * and the audit row must still be saved.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest request, String ip) {
        checkRateLimit(ip);
        String email = normalize(request.email());
        Optional<User> found = userRepository.findByEmailIgnoreCase(email);

        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.record(email, null, "LOGIN_FAILED", "User", null, "Unknown account");
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID);
        }

        User user = found.get();
        if (!user.isEnabled()) {
            passwordEncoder.matches(request.password(), dummyHash);
            auditService.record(email, user.getRole().name(), "LOGIN_BLOCKED", "User", user.getId(), "Account disabled");
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID);
        }

        if (user.isLocked()) {
            auditService.record(email, user.getRole().name(), "LOGIN_BLOCKED", "User", user.getId(), "Account locked");
            throw lockedError(user);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            int max = props.security().maxFailedLogins();
            if (attempts >= max) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(LocalDateTime.now().plusMinutes(props.security().lockoutMinutes()));
                userRepository.save(user);
                auditService.record(email, user.getRole().name(), "ACCOUNT_LOCKED", "User", user.getId(),
                    max + " wrong passwords in a row");
                throw lockedError(user);
            }
            user.setFailedLoginAttempts(attempts);
            userRepository.save(user);
            auditService.record(email, user.getRole().name(), "LOGIN_FAILED", "User", user.getId(),
                "Wrong password (attempt " + attempts + " of " + max + ")");
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID);
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);
        auditService.record(email, user.getRole().name(), "LOGIN_SUCCESS", "User", user.getId(), null);
        return issueToken(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return userRepository.findWithCustomerById(userId)
            .map(UserResponse::from)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in"));
    }

    private AuthResponse issueToken(User user) {
        return new AuthResponse(jwtService.createToken(user), "Bearer", jwtService.getExpirySeconds(),
            UserResponse.from(user));
    }

    private void checkRateLimit(String ip) {
        if (!rateLimiter.tryAcquire(ip == null ? "unknown" : ip)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Please wait a minute and try again.");
        }
    }

    private ApiException lockedError(User user) {
        String until = user.getLockedUntil().format(DateTimeFormatter.ofPattern("HH:mm"));
        return new ApiException(HttpStatus.LOCKED,
            "Too many failed attempts. This account is locked until " + until + ". Please try again later.");
    }

    static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
