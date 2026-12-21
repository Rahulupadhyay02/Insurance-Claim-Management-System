package com.rahul.insurance.service;

import com.rahul.insurance.dto.CustomerRequest;
import com.rahul.insurance.dto.CustomerResponse;
import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import com.rahul.insurance.repository.ClaimRepository;
import com.rahul.insurance.repository.CustomerRepository;
import com.rahul.insurance.repository.UserRepository;
import com.rahul.insurance.security.AuthUser;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Customer records.
 * - Staff can see all customers; a customer can see and edit only their own profile.
 * - A customer cannot change their own email (it is their login), only staff can.
 * - Customers with claims cannot be deleted, so the claim history stays intact.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final ClaimRepository claimRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public CustomerResponse createCustomer(CustomerRequest request) {
        String email = AuthService.normalize(request.getEmail());
        if (customerRepository.existsByEmail(email)) {
            throw new BusinessException("A customer with email '" + email + "' already exists");
        }
        Customer saved = customerRepository.save(Customer.builder()
            .firstName(request.getFirstName().trim())
            .lastName(request.getLastName().trim())
            .email(email)
            .phone(request.getPhone())
            .address(request.getAddress())
            .build());
        auditService.record("CUSTOMER_CREATED", "Customer", saved.getId(), email);
        return CustomerResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        var withLogin = userRepository.findLinkedCustomerIds();
        return customerRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
            .map(c -> CustomerResponse.from(c, withLogin.contains(c.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long id) {
        currentUser.checkCanAccessCustomer(id, "Customer", id);
        return CustomerResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getMyProfile() {
        Long customerId = currentUser.get().customerId();
        if (customerId == null) throw new ResourceNotFoundException("This account has no customer profile");
        return CustomerResponse.from(getEntity(customerId));
    }

    public CustomerResponse updateCustomer(Long id, CustomerRequest request) {
        currentUser.checkCanAccessCustomer(id, "Customer", id);
        AuthUser caller = currentUser.get();
        Customer customer = getEntity(id);

        String newEmail = AuthService.normalize(request.getEmail());
        if (!customer.getEmail().equalsIgnoreCase(newEmail)) {
            if (!caller.isStaff()) {
                throw new BusinessException("Your email is your login. Please contact support to change it.");
            }
            if (customerRepository.existsByEmail(newEmail) || userRepository.existsByEmailIgnoreCase(newEmail)) {
                throw new BusinessException("Email '" + newEmail + "' is already in use");
            }
            customer.setEmail(newEmail);
            // Keep the login email in step with the profile email.
            userRepository.findByCustomerId(id).ifPresent(u -> u.setEmail(newEmail));
        }

        customer.setFirstName(request.getFirstName().trim());
        customer.setLastName(request.getLastName().trim());
        customer.setPhone(request.getPhone());
        customer.setAddress(request.getAddress());
        userRepository.findByCustomerId(id)
            .ifPresent(u -> u.setFullName(customer.getFirstName() + " " + customer.getLastName()));

        auditService.record("CUSTOMER_UPDATED", "Customer", id, null);
        return CustomerResponse.from(customer);
    }

    public void deleteCustomer(Long id) {
        Customer customer = getEntity(id);
        if (claimRepository.countByPolicyCustomerId(id) > 0) {
            throw new BusinessException("This customer has claims, so the record must be kept for audit. Cancel their policies instead.");
        }
        userRepository.findByCustomerId(id).ifPresent(userRepository::delete);
        customerRepository.delete(customer);
        auditService.record("CUSTOMER_DELETED", "Customer", id, customer.getEmail());
    }

    /** Internal use: the entity without access checks. */
    @Transactional(readOnly = true)
    public Customer getEntity(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }
}
