package com.rahul.insurance.service;

import com.rahul.insurance.dto.CreateStaffRequest;
import com.rahul.insurance.dto.UserResponse;
import com.rahul.insurance.entity.User;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import com.rahul.insurance.repository.UserRepository;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Admin-only account management. Customers sign up themselves;
 * adjusters and admins can only be created here.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final CurrentUser currentUser;

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return userRepository.findAllByOrderByCreatedAtDesc().stream().map(UserResponse::from).toList();
    }

    public UserResponse createStaff(CreateStaffRequest request) {
        if (request.role() == User.Role.CUSTOMER) {
            throw new BusinessException("Customers create their own accounts by signing up");
        }
        String email = AuthService.normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("An account with this email already exists");
        }
        User user = userRepository.save(User.builder()
            .email(email)
            .fullName(request.fullName().trim())
            .passwordHash(passwordEncoder.encode(request.password()))
            .role(request.role())
            .build());
        auditService.record("USER_CREATED", "User", user.getId(), "Created " + user.getRole() + " account " + email);
        return UserResponse.from(user);
    }

    public UserResponse setEnabled(Long id, boolean enabled) {
        User user = find(id);
        if (!enabled && Objects.equals(user.getId(), currentUser.get().id())) {
            throw new BusinessException("You cannot disable your own account");
        }
        user.setEnabled(enabled);
        auditService.record(enabled ? "USER_ENABLED" : "USER_DISABLED", "User", id, user.getEmail());
        return UserResponse.from(user);
    }

    public UserResponse unlock(Long id) {
        User user = find(id);
        user.setLockedUntil(null);
        user.setFailedLoginAttempts(0);
        auditService.record("USER_UNLOCKED", "User", id, user.getEmail());
        return UserResponse.from(user);
    }

    private User find(Long id) {
        return userRepository.findWithCustomerById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
