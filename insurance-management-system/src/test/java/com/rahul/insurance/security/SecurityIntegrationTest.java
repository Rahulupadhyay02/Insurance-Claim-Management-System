package com.rahul.insurance.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.entity.Customer;
import com.rahul.insurance.entity.Policy;
import com.rahul.insurance.entity.User;
import com.rahul.insurance.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end checks of the security rules through the real HTTP layer.
 * Each test runs in a transaction that is rolled back afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    private static final String PASSWORD = "Strong@Pass1";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired CustomerRepository customers;
    @Autowired PolicyRepository policies;
    @Autowired ClaimRepository claims;
    @Autowired PasswordEncoder encoder;

    private Customer alice;
    private Customer bob;
    private Policy alicePolicy;
    private Claim aliceClaim;
    private Claim bobClaim;

    @BeforeEach
    void setUp() {
        alice = customers.save(Customer.builder().firstName("Alice").lastName("A").email("alice@test.dev").phone("9000000001").build());
        bob = customers.save(Customer.builder().firstName("Bob").lastName("B").email("bob@test.dev").phone("9000000002").build());
        user("alice@test.dev", User.Role.CUSTOMER, alice);
        user("bob@test.dev", User.Role.CUSTOMER, bob);
        user("adjuster@test.dev", User.Role.ADJUSTER, null);
        user("admin@test.dev", User.Role.ADMIN, null);

        alicePolicy = policy("POL-A", alice);
        Policy bobPolicy = policy("POL-B", bob);
        aliceClaim = claim(alicePolicy, Claim.RiskLevel.LOW);
        bobClaim = claim(bobPolicy, Claim.RiskLevel.HIGH);
    }

    // ── Authentication ───────────────────────────────────────────────────

    @Test
    @DisplayName("API calls without a token are rejected with 401")
    void noTokenIsRejected() throws Exception {
        mvc.perform(get("/api/claims")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/customers")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A forged or tampered token is rejected")
    void forgedTokenIsRejected() throws Exception {
        String token = login("alice@test.dev");
        String tampered = token.substring(0, token.length() - 4) + "AAAA";
        mvc.perform(get("/api/claims").header("Authorization", "Bearer " + tampered))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/claims").header("Authorization", "Bearer not.a.jwt"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Unknown email and wrong password give the same error (no user enumeration)")
    void sameErrorForUnknownAndWrongPassword() throws Exception {
        String unknown = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", "nobody@test.dev", "password", "Whatever1A"))))
            .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String wrong = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", "alice@test.dev", "password", "Wrong@Pass1"))))
            .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertEquals(json.readTree(unknown).get("message"), json.readTree(wrong).get("message"));
    }

    @Test
    @DisplayName("Account locks after 5 wrong passwords, even with the right password afterwards")
    void accountLocksAfterFailedAttempts() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content(body(Map.of("email", "alice@test.dev", "password", "Wrong@Pass1"))))
                .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", "alice@test.dev", "password", "Wrong@Pass1"))))
            .andExpect(status().isLocked());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", "alice@test.dev", "password", PASSWORD))))
            .andExpect(status().isLocked());
    }

    @Test
    @DisplayName("Sign-up rejects weak passwords and stores only a BCrypt hash")
    void registerValidatesPasswordAndHashesIt() throws Exception {
        Map<String, String> weak = Map.of("firstName", "Carl", "lastName", "C", "email", "carl@test.dev",
            "phone", "9000000003", "password", "password");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(weak)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.password").exists());

        Map<String, String> ok = Map.of("firstName", "Carl", "lastName", "C", "email", "Carl@Test.dev",
            "phone", "9000000003", "password", PASSWORD);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body(ok)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        User carl = users.findByEmailIgnoreCase("carl@test.dev").orElseThrow();
        assertTrue(carl.getPasswordHash().startsWith("$2"));
        assertNotEquals(PASSWORD, carl.getPasswordHash());
    }

    @Test
    @DisplayName("Sign-up cannot be used to become an admin (mass assignment)")
    void registerIgnoresRoleField() throws Exception {
        String content = "{\"firstName\":\"Eve\",\"lastName\":\"E\",\"email\":\"eve@test.dev\",\"phone\":\"9000000004\","
            + "\"password\":\"" + PASSWORD + "\",\"role\":\"ADMIN\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(content))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.role").value("CUSTOMER"));
    }

    // ── Roles (what kind of action) ─────────────────────────────────────

    @Test
    @DisplayName("Customers cannot list all customers, approve claims, or read the audit log")
    void customerRoleLimits() throws Exception {
        String token = login("alice@test.dev");
        mvc.perform(get("/api/customers").header("Authorization", bearer(token))).andExpect(status().isForbidden());
        mvc.perform(put("/api/claims/" + aliceClaim.getId() + "/approve").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reviewNotes", "approve myself"))))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/audit-logs").header("Authorization", bearer(token))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Adjusters cannot manage users or create policies")
    void adjusterRoleLimits() throws Exception {
        String token = login("adjuster@test.dev");
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(token))).andExpect(status().isForbidden());
        mvc.perform(post("/api/claims").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("policyId", alicePolicy.getId(), "description", "Adjuster filing a claim",
                    "claimAmount", 100, "incidentDate", LocalDateTime.now().minusDays(1).toString()))))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("High-risk claims need an admin to approve them")
    void highRiskNeedsAdmin() throws Exception {
        String adjuster = login("adjuster@test.dev");
        mvc.perform(put("/api/claims/" + bobClaim.getId() + "/approve").header("Authorization", bearer(adjuster))
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reviewNotes", "looks fine"))))
            .andExpect(status().isForbidden());

        String admin = login("admin@test.dev");
        mvc.perform(put("/api/claims/" + bobClaim.getId() + "/approve").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reviewNotes", "Verified with hospital"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.reviewedBy").value("admin@test.dev"));
    }

    @Test
    @DisplayName("A decision needs a written reason")
    void decisionNeedsReason() throws Exception {
        String adjuster = login("adjuster@test.dev");
        mvc.perform(put("/api/claims/" + aliceClaim.getId() + "/reject").header("Authorization", bearer(adjuster))
                .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reviewNotes", " "))))
            .andExpect(status().isBadRequest());
    }

    // ── Ownership (which records) ───────────────────────────────────────

    @Test
    @DisplayName("IDOR: a customer cannot read another customer's claim, policy or profile")
    void customerCannotSeeOthersData() throws Exception {
        String token = login("alice@test.dev");
        mvc.perform(get("/api/claims/" + bobClaim.getId()).header("Authorization", bearer(token)))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/claims/" + bobClaim.getId() + "/timeline").header("Authorization", bearer(token)))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/customers/" + bob.getId()).header("Authorization", bearer(token)))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/policies/customer/" + bob.getId()).header("Authorization", bearer(token)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("The claims list only contains the customer's own claims")
    void claimListIsScoped() throws Exception {
        String token = login("alice@test.dev");
        mvc.perform(get("/api/claims").header("Authorization", bearer(token)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].id").value(aliceClaim.getId()));

        String adjuster = login("adjuster@test.dev");
        mvc.perform(get("/api/claims").header("Authorization", bearer(adjuster)))
            .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("A customer cannot file a claim on someone else's policy")
    void cannotClaimOnOthersPolicy() throws Exception {
        String token = login("bob@test.dev");
        mvc.perform(post("/api/claims").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("policyId", alicePolicy.getId(), "description", "Trying to claim on Alice's policy",
                    "claimAmount", 1000, "incidentDate", LocalDateTime.now().minusDays(1).toString()))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Customers never see fraud scores; staff do")
    void riskHiddenFromCustomers() throws Exception {
        mvc.perform(get("/api/claims/" + aliceClaim.getId()).header("Authorization", bearer(login("alice@test.dev"))))
            .andExpect(jsonPath("$.risk").value(nullValue()))
            .andExpect(jsonPath("$.reviewedBy").value(nullValue()));
        mvc.perform(get("/api/claims/" + aliceClaim.getId()).header("Authorization", bearer(login("adjuster@test.dev"))))
            .andExpect(jsonPath("$.risk.level").value("LOW"))
            .andExpect(jsonPath("$.risk.score").value(20));
    }

    @Test
    @DisplayName("A customer cannot change their login email through the profile")
    void customerCannotChangeEmail() throws Exception {
        String token = login("alice@test.dev");
        mvc.perform(put("/api/customers/" + alice.getId()).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("firstName", "Alice", "lastName", "A", "email", "bob@test.dev", "phone", "9000000001"))))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Admin can give an existing customer record a login; others cannot")
    void adminCreatesLoginForExistingCustomer() throws Exception {
        Customer legacy = customers.save(Customer.builder().firstName("Old").lastName("Record")
            .email("legacy@test.dev").phone("9000000009").build());
        String body = body(Map.of("temporaryPassword", PASSWORD));

        mvc.perform(post("/api/admin/customers/" + legacy.getId() + "/login").header("Authorization", bearer(login("adjuster@test.dev")))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isForbidden());

        mvc.perform(post("/api/admin/customers/" + legacy.getId() + "/login").header("Authorization", bearer(login("admin@test.dev")))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.customerId").value(legacy.getId()));

        login("legacy@test.dev");

        mvc.perform(post("/api/admin/customers/" + legacy.getId() + "/login").header("Authorization", bearer(login("admin@test.dev")))
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Self sign-up cannot take over an existing customer record")
    void signupCannotClaimExistingRecord() throws Exception {
        customers.save(Customer.builder().firstName("Old").lastName("Record").email("legacy2@test.dev").phone("9000000008").build());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("firstName", "Mallory", "lastName", "M", "email", "legacy2@test.dev",
                    "phone", "9000000007", "password", PASSWORD))))
            .andExpect(status().isBadRequest());
    }

    // ── File upload ─────────────────────────────────────────────────────

    @Test
    @DisplayName("Uploads: real PDF accepted with a cleaned name; disguised file rejected")
    void uploadChecksRealFileType() throws Exception {
        String token = login("alice@test.dev");
        byte[] pdf = "%PDF-1.7\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes();
        mvc.perform(multipart("/api/claims/" + aliceClaim.getId() + "/documents")
                .file(new MockMultipartFile("file", "../../etc/hospital bill<script>.pdf", "application/pdf", pdf))
                .header("Authorization", bearer(token)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.fileName").value(not(containsString(".."))))
            .andExpect(jsonPath("$.fileName").value(not(containsString("<"))))
            .andExpect(jsonPath("$.fileName").value(endsWith(".pdf")));

        byte[] script = "<?php system($_GET['c']); ?>".getBytes();
        mvc.perform(multipart("/api/claims/" + aliceClaim.getId() + "/documents")
                .file(new MockMultipartFile("file", "invoice.pdf", "application/pdf", script))
                .header("Authorization", bearer(token)))
            .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    @DisplayName("Uploads: a customer cannot attach files to someone else's claim")
    void uploadRespectsOwnership() throws Exception {
        byte[] pdf = "%PDF-1.7\n%%EOF".getBytes();
        mvc.perform(multipart("/api/claims/" + bobClaim.getId() + "/documents")
                .file(new MockMultipartFile("file", "x.pdf", "application/pdf", pdf))
                .header("Authorization", bearer(login("alice@test.dev"))))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Important actions are written to the audit log")
    void actionsAreAudited() throws Exception {
        String adjuster = login("adjuster@test.dev");
        mvc.perform(put("/api/claims/" + aliceClaim.getId() + "/reject").header("Authorization", bearer(adjuster))
            .contentType(MediaType.APPLICATION_JSON).content(body(Map.of("reviewNotes", "Not covered"))));

        String admin = login("admin@test.dev");
        JsonNode page = json.readTree(mvc.perform(get("/api/admin/audit-logs").header("Authorization", bearer(admin)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String all = page.get("content").toString();
        assertTrue(all.contains("CLAIM_REJECTED"));
        assertTrue(all.contains("LOGIN_SUCCESS"));
        assertFalse(all.contains(PASSWORD), "Passwords must never be written to the audit log");
    }

    @Test
    @DisplayName("Security headers are set on responses")
    void securityHeaders() throws Exception {
        mvc.perform(get("/api/claims").header("Authorization", bearer(login("alice@test.dev"))))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().exists("Referrer-Policy"));
    }

    // ── Helpers ─────────────────────────────────────────────────────────

    private void user(String email, User.Role role, Customer customer) {
        users.save(User.builder().email(email).fullName(email).passwordHash(encoder.encode(PASSWORD))
            .role(role).customer(customer).build());
    }

    private Policy policy(String number, Customer c) {
        return policies.save(Policy.builder().policyNumber(number).policyType("HEALTH")
            .coverageAmount(new BigDecimal("500000")).premiumAmount(new BigDecimal("10000"))
            .startDate(LocalDate.now().minusMonths(6)).endDate(LocalDate.now().plusMonths(6))
            .status(Policy.PolicyStatus.ACTIVE).customer(c).build());
    }

    private Claim claim(Policy p, Claim.RiskLevel level) {
        return claims.save(Claim.builder().policy(p).claimAmount(new BigDecimal("25000"))
            .description("Hospital treatment for fever with doctor consultation")
            .incidentDate(LocalDateTime.now().minusDays(3)).status(Claim.ClaimStatus.PENDING)
            .riskLevel(level).riskScore(level == Claim.RiskLevel.HIGH ? 85 : 20)
            .recommendedAction(level == Claim.RiskLevel.HIGH ? "INVESTIGATION" : "NORMAL")
            .scoringStatus(Claim.ScoringStatus.COMPLETED).build());
    }

    private String login(String email) throws Exception {
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(body(Map.of("email", email, "password", PASSWORD))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res).get("token").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String body(Object o) throws Exception {
        return json.writeValueAsString(o);
    }
}
