# ClaimDesk: Insurance Claim Management System

A full-stack insurance claims platform. Customers file and track claims, adjusters review them, and every claim gets an automated fraud-risk check that explains its reasons.

Built with **Java 21 · Spring Boot 3 · Spring Security (JWT) · MySQL · React 19 · TypeScript · Tailwind CSS · Docker · GitHub Actions**, and an LLM (Groq) for claim-text analysis.

![Claim review with the explainable risk panel](docs/screenshots/claim-review.png)

---

## What it does

**Customers**
- Sign up, see their policies, and file a claim in one short form
- Upload bills, reports and photos (PDF, PNG, JPG)
- Follow each claim through *Submitted → Checks → Review → Decision*, with the reason for the decision

**Claims adjusters**
- A review queue sorted by risk, with filters, search and paging
- A risk panel for each claim that shows *why* it scored the way it did: claim history factors, red flags, and the LLM's reading of the description
- Approve or reject with a required written reason

**Admins**
- Approve high-risk claims (adjusters can't: a four-eyes rule)
- Create policies, manage team accounts, unlock locked accounts
- Read the audit log of every sign-in, decision, upload and admin change

| Staff overview | Review queue |
|---|---|
| ![Overview](docs/screenshots/staff-overview.png) | ![Queue](docs/screenshots/review-queue.png) |

| Customer claim page | Sign in |
|---|---|
| ![Customer claim](docs/screenshots/customer-claim.png) | ![Login](docs/screenshots/login.png) |

---

## How the risk engine works

Each new claim is saved immediately, then scored in the background (so the customer never waits for the LLM):

```mermaid
flowchart LR
    C[New claim] --> H[Customer history<br/>frequency · amount · timing · treatment]
    C --> L[Description check<br/>LLM, or rule-based fallback]
    H -->|45%| E[Risk engine]
    L -->|55%| E
    E --> S{Score 0–100}
    S -->|below 35| LOW[Low: fast-track]
    S -->|35–69| MED[Medium: manual review]
    S -->|70+| HIGH[High: investigate,<br/>admin approval needed]
```

- **History branch:** how often the customer claims, the amount compared with their coverage and past claims, timing (for example, a claim days after a policy starts), and repeated claim types.
- **Description branch:** an LLM rates the plausibility and detail of the claim text. Without an API key, a built-in rule-based checker is used instead.
- **Escalation rules:** if both branches see risk, the score is raised; if both are clean, it is capped. Weights and thresholds live in `application.properties`, not in code.
- **Customers never see scores.** Showing them would teach a fraudster how to beat the engine.

---

## Security

This project is built to show secure design, mapped to the OWASP Top 10 (2021) and the OWASP Top 10 for LLM apps.

| Risk | What this app does |
|---|---|
| **A01 Broken access control** | Role checks on every endpoint (`@PreAuthorize`), **plus** record-level checks: a customer only ever gets their own policies, claims and files. Other people's records return **404, not 403**, so IDs can't be probed. Adjusters can't file claims, and high-risk approvals need an admin. |
| **A02 Cryptographic failures** | Passwords hashed with **BCrypt (cost 12)**. JWTs signed with HS256 and a secret of 32+ characters from the environment. No secrets in the code. |
| **A03 Injection** | JPA with bound parameters only. Strict input validation on every request DTO. |
| **A04 Insecure design** | Separation of duties, a required reason for every decision, frozen scores after a decision, and request DTOs that ignore unexpected fields such as `"role": "ADMIN"` (mass assignment). |
| **A05 Security misconfiguration** | Deny-by-default rules, CORS limited to the configured origins, security headers (`X-Frame-Options: DENY`, `nosniff`, Referrer-Policy, Permissions-Policy), no stack traces in errors, and only the health endpoint exposed by Actuator. |
| **A06 Vulnerable components** | Dependabot, `npm audit`, Trivy image and filesystem scans, and CodeQL in CI. |
| **A07 Authentication failures** | Per-IP login rate limiting, **account lockout** after 5 wrong passwords, the same error and timing for "unknown email" and "wrong password" (no user enumeration), and the user re-loaded on every request so disabling an account takes effect at once. |
| **A08 Data integrity** | File uploads are checked by their **real bytes** (magic numbers), not the name or browser type. They also have a size and count limit, a cleaned file name (no `../`), a SHA-256 hash, and are always downloaded as attachments. |
| **A09 Logging and monitoring** | An append-only **audit log** with actor, action, record, IP and time. Control characters are stripped to stop fake log lines, and passwords are never logged. |
| **LLM01 Prompt injection** | Claim text is untrusted: it is length-limited, its angle brackets are escaped, and it is fenced in tags the model is told never to obey. Phrases like *"ignore previous instructions"* are detected and **force a high score**. The LLM is only one input, never the decision-maker. |

These rules are proven by **27 security tests** (`SecurityIntegrationTest`, `SecurityUnitTest`) that run in CI. They cover forged tokens, IDOR, lockout, role limits, mass assignment, disguised uploads, prompt injection and more.

**Trade-off I chose:** the JWT is kept in `sessionStorage` and sent as a Bearer header. This makes CSRF impossible (no cookies) and the token ends when the tab closes. The cost is that an XSS bug could read it, which React's escaping and the lack of any raw-HTML rendering guard against. An httpOnly cookie with CSRF tokens is the alternative.

---

## Run it

### Fastest: demo mode (no database needed)

Needs Java 21 and Node 20+.

```bash
./start.sh demo
```

Open http://localhost:5173 and use the **Try a demo account** buttons on the sign-in page:

| Role | Email | Password |
|---|---|---|
| Customer | priya@demo.icms | Customer@1234 |
| Adjuster | adjuster@demo.icms | Adjuster@1234 |
| Admin | admin@demo.icms | Admin@1234 |

Demo mode uses an in-memory database, so data resets on restart.

### With your own MySQL

1. `cp .env.example .env` and fill it in. Set `JWT_SECRET` (`openssl rand -base64 48`), the MySQL settings, and `ADMIN_EMAIL` / `ADMIN_PASSWORD` (12+ characters) for your first admin.
2. `./start.sh`

> **Upgrading from v1?** Your existing customers, policies and claims are kept: new tables and columns are added automatically. v1 had no logins, so:
> 1. Set `ADMIN_EMAIL` and `ADMIN_PASSWORD` in `.env` to create the first admin.
> 2. Sign in as that admin, open **Customers**, and use **Create login** for each existing customer.
>
> Customers can't sign up with an email that already belongs to a customer record. Without email verification, that would let anyone take over someone else's claims.

### With Docker

```bash
cp .env.example .env     # set MYSQL_PASSWORD, MYSQL_ROOT_PASSWORD, JWT_SECRET, ADMIN_*
docker compose up --build
```

Open http://localhost:8080. The React app is built into the Spring Boot jar, so one container serves both the site and the API.

### Optional: real LLM analysis

Add a free Groq API key (https://console.groq.com/keys) as `GROQ_API_KEY` in `.env`.

---

## Deploy (Railway)

The repo deploys as one Docker service plus a MySQL database.

1. Push this repo to GitHub, then on https://railway.app create a project **from the GitHub repo**. Railway finds the `Dockerfile`.
2. Add a **MySQL** database to the project.
3. On the app service, set these variables:
   - `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_DATABASE` from Railway's MySQL variables (`${{MySQL.MYSQLHOST}}` and so on)
   - `JWT_SECRET`: a new random value
   - `ADMIN_EMAIL`, `ADMIN_PASSWORD`
   - `APP_CORS_ORIGINS`: your public URL, for example `https://claimdesk.up.railway.app`
   - Optional: `GROQ_API_KEY`. For a public portfolio demo: `APP_DEMO_DATA=true`, and the build arg `VITE_SHOW_DEMO_LOGINS=true`
4. Generate a public domain in the service settings. The health check is `/actuator/health`.

---

## API

Interactive docs: **http://localhost:8080/swagger-ui.html** (click *Authorize* and paste a token from `POST /api/auth/login`).

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me` |
| Claims | `GET /api/claims?status=OPEN&risk=HIGH&q=&page=&sort=riskScore`, `POST /api/claims`, `GET /api/claims/{id}`, `GET /api/claims/{id}/timeline`, `PUT /api/claims/{id}/start-review`, `PUT /api/claims/{id}/approve`, `PUT /api/claims/{id}/reject`, `POST /api/claims/{id}/recalculate-risk` |
| Documents | `POST /api/claims/{id}/documents`, `GET /api/claims/{id}/documents`, `GET /api/claims/documents/{docId}/download` |
| Policies | `GET /api/policies`, `POST /api/policies`, `PUT /api/policies/{id}/status` |
| Customers | `GET /api/customers`, `GET /api/customers/me`, `PUT /api/customers/{id}` |
| Dashboard | `GET /api/stats`, `GET /api/stats/me` |
| Admin | `GET/POST /api/admin/users`, `POST /api/admin/customers/{id}/login`, `PUT /api/admin/users/{id}/status`, `POST /api/admin/users/{id}/unlock`, `GET /api/admin/audit-logs` |

(The old `InsuranceCMS.postman_collection.json` is from v1 and does not send tokens; use Swagger instead.)

---

## Tests

```bash
cd insurance-management-system && ./mvnw test     # 31 tests, about 1 minute, no database needed
cd insurance-frontend && npm run typecheck && npm run build
```

---

## Project structure

```
insurance-management-system/          Spring Boot API
  config/       security rules, JWT/CORS/risk settings, demo data
  security/     JWT filter, current user + ownership checks, rate limiter
  controller/   REST endpoints (role checks with @PreAuthorize)
  service/      business rules, risk engine, background scoring, uploads, audit
  entity/, repository/, dto/
insurance-frontend/                   React + TypeScript app
  src/pages/customer, src/pages/staff, src/components, src/lib (API client, auth)
Dockerfile, docker-compose.yml        one-image build, MySQL
.github/workflows/                    CI + security scans
```
