package com.rahul.insurance.service;

/** Published after a claim is saved, or when staff ask for a re-score. */
public record ClaimSubmittedEvent(Long claimId) {}
