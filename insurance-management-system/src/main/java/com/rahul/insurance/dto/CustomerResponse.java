package com.rahul.insurance.dto;

import com.rahul.insurance.entity.Customer;

import java.time.LocalDateTime;

public record CustomerResponse(
    Long id, String firstName, String lastName, String fullName,
    String email, String phone, String address, LocalDateTime createdAt
) {
    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(),
            c.getFirstName() + " " + c.getLastName(), c.getEmail(), c.getPhone(), c.getAddress(), c.getCreatedAt());
    }
}
