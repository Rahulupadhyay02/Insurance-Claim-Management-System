package com.rahul.insurance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Approve / reject decision. A reason is required so every decision is explainable. */
public record ReviewRequest(
    @NotBlank(message = "Please add a short reason for this decision")
    @Size(max = 1000, message = "Reason must be under 1000 characters")
    String reviewNotes
) {}
