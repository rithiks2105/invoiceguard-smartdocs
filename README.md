# The Invoice That Almost Got Paid: Rithik S

**Local and hosted prototype verified on eight synthetic invoice fixtures. [Live demo](https://invoiceguard-smartdocs.onrender.com). Demo video pending.**

## The problem, in my words

Council clerks need reliable structured invoice data without retyping every document. Extraction alone is not enough: the workflow must expose missing or inconsistent information, catch repeat submissions and require a human to compare the results with the original. This prototype records approvals, not payments.

## Questions I asked (and the answers), and questions I'd still ask

See [Questions and Assumptions](docs/QUESTIONS_AND_ASSUMPTIONS.md). No customer answers have been received or claimed in this draft.

## Assumptions I made

English invoices, one invoice per upload, PDF/JPEG/PNG up to 8 MB, simple quantity/unit-price lines and subtotal + tax = total. The demo uses fictional data only, has a single local clerk and does not connect to a payment system.

## What I built and how to run it

A React/Vite frontend and Spring Boot 4.0.3 (Java 17) REST API, with MySQL 8 and Spring Data JPA/Hibernate. The backend sends a small document directly to a configurable Gemini multimodal model, parses JSON to typed Java records and independently validates data using BigDecimal. Original documents and original/current extraction values are stored in MySQL. The clerk can edit fields, see warnings next to affected fields, rotate scanned previews without changing the stored document, revalidate and confirm approval. A SHA-256 file fingerprint and normalized supplier/invoice fingerprint detect repeats; unique approval keys protect against simultaneous duplicate approvals.

### Prerequisites

- JDK 17, Maven 3.9+, Node.js 20.19+/22.12+ (Node 24 works here), npm, Docker Desktop (recommended) or MySQL 8
- An API key from Google AI Studio and a supported multimodal model with PDF/image and JSON output.
- Use synthetic documents only until the council authorizes an external AI processor.

### Database — Docker (recommended)

Use a separate MySQL 8.4 container on 127.0.0.1:3307. It has its own named volume and never mounts the existing local MySQL data directory. No existing root credentials are needed.

Open Docker Desktop, wait for the engine to start, then run from the repository root:

```bash
read -s 'DB_PASSWORD?Choose an InvoiceGuard database password: '; export DB_PASSWORD; echo
docker compose up -d --wait
docker compose ps
```

The database and application account are created automatically on the first run. Keep the same password on future runs: MySQL does not reinitialize accounts when the named volume already exists. The randomly generated root password is not required for this application. Do not share container logs that could contain it. To stop the project without deleting its data, run `docker compose stop`. Never use `docker compose down -v` unless intentionally deleting the project's database.

### Database — existing local MySQL (alternative)

Start MySQL locally. Sign in as a MySQL administrator (e.g. `mysql -u root -p`) and run:

```sql
CREATE DATABASE IF NOT EXISTS invoiceguard CHARACTER SET utf8mb4;
CREATE USER 'invoiceguard'@'localhost' IDENTIFIED BY 'REPLACE_WITH_YOUR_PASSWORD';
GRANT ALL PRIVILEGES ON invoiceguard.* TO 'invoiceguard'@'localhost';
```

Replace the password before executing; if that user already exists, use its existing password or adjust the grants deliberately. Hibernate creates project tables; no existing databases need to be modified.

### Quick restart (Docker)

Open Docker Desktop and wait until it is running. From the repository root, execute:

```bash
./scripts/start-backend.sh
```

The script asks privately for the same database password used on the first run and your Gemini key (unless already exported), starts the existing database, verifies the connection and starts Spring Boot on port 8081. Credentials are not written to a file. Port 8081 avoids a conflict with another local Tomcat server on 8080. If Docker is stopped, start it first; the named volume retains the invoice records. Do not reset the volume.

### Backend (terminal 1)

```bash
cd backend
export DB_USERNAME=invoiceguard
export DB_URL=jdbc:mysql://127.0.0.1:3307/invoiceguard
read -s 'DB_PASSWORD?MySQL password: '; export DB_PASSWORD; echo
read -s 'GEMINI_API_KEY?Gemini API key: '; export GEMINI_API_KEY; echo
export GEMINI_MODEL=gemini-3.5-flash-lite
mvn spring-boot:run
```

If using a pre-existing MySQL server rather than Docker, change DB_URL to its port (usually 3306). Enter the same DB_PASSWORD used when initializing the container. The read commands shown use zsh (macOS). Set a different model name if your account lists a different compatible model. Do not commit keys, passwords or real invoices; shell environment variables are used rather than hardcoded secrets. Without a working API key, uploads are explicitly marked extraction failed and can be manually reviewed; there is no fake AI output.

### Frontend (terminal 2)

```bash
cd frontend
npm ci
npm run dev
```

Open http://127.0.0.1:5173. The Vite development server proxies API requests to port 8081. Start with the clean file in sample-invoices, check the original and extracted fields, then upload the duplicate.

### Hosted deployment

See [Deployment guide](docs/DEPLOYMENT.md). The Dockerfile packages the React build and Spring Boot into one service; the live Render Free service uses a separate TiDB Cloud Starter MySQL-compatible database. Open https://invoiceguard-smartdocs.onrender.com and sign in as `reviewer` using the password provided privately to the hiring team. The hosted mode accepts only the bundled synthetic fixture hashes, with a limited upload/retry budget and shared demo state. Free hosting may take a minute or more to wake up. All eight hosted scenarios were exercised; see the verification log for screenshot-based evidence.

### Design choices and limitations

- Distinguish missing/uncertain extraction from validation failure, and never equate an AI answer with a verified invoice. AI output is untrusted, and a clerk must confirm the source.
- Exact file and normalized supplier/invoice keys are deterministic, but not a full supplier master or fuzzy matching system. Different spellings, corrected numbering or reused numbers can cause missed or false matches. Repeated-file approval is guarded by a database uniqueness constraint. Original extracted and current business keys are checked against existing invoices so simply editing a detected duplicate number does not hide the original match. This may conservatively block misread original identifiers; no override is implemented.
- Refresh queue reloads the invoice list and dashboard counts without replacing the selected invoice or its unsaved edits. It is not a fresh extraction or a reset; another reviewer’s changes to the selected record may require reselection.
- The prototype uses a single invoice table with JSON snapshots for line items rather than a full normalized accounting schema. This keeps scope small and preserves the source extraction. Original extraction and current values plus timestamps are retained; there is not yet a complete per-field audit trail.
- Assumes two decimal monetary precision with a one-cent discrepancy tolerance. Freight, discounts, tax-inclusive pricing, credits, mixed currencies and PO/receipt reconciliation need more business rules.
- Local mode has no authentication and is loopback-only by default. Optional hosted demo mode uses shared reviewer authentication and synthetic fixture restriction, not production identity or access control. No malware scanning, retention policy, background processing or production-grade storage. Do not expose real invoices or credentials.
- The original Gemini 3.8 Flash worked on multiple fixtures but experienced timeouts and HTTP 503. The default was changed to Gemini 3.5 Flash-Lite for lower-latency extraction; it successfully extracted the remaining four distinct fixtures, and the model remains configurable via GEMINI_MODEL. General model availability, rate limits and extraction accuracy across unseen documents remain unverified; never interpret the status as a guarantee of payment correctness.

AI API reference: https://ai.google.dev/api/generate-content and https://ai.google.dev/gemini-api/docs/document-processing

## How I checked it works

See [Verification Log](docs/VERIFICATION_LOG.md). Source and test compilation, 16 directly executed JUnit test methods (including 5 mocked service workflow tests), and the frontend production build passed. Standard `mvn test` also passed all 16 tests with zero failures, errors or skips on 1 January 2027. The eight fictional sample documents are in sample-invoices with expected data. All eight ultimately produced correct invoice fields (including the expected null invoice number; the exact duplicate reused extraction). Two documents initially failed extraction and recovered after retry/model change. Both duplicate cases were blocked; inconsistent total, missing number and invalid date were flagged. The multipage and rotated scan extracted correctly, with a conservative note on the multipage PDF. The actual final local API responses and verification notes are in docs. After correcting a hosted fixture allowlist error and adding regression tests, Maven Surefire passed **22 tests** with zero failures, errors or skips. Hosted screenshots show all eight fixtures processed, two synthetic records approved and six needing attention (including two duplicates). Records remained after a redeploy. These hosted results are UI evidence, not independently captured cloud API responses. Run `mvn test` in backend.

## How I used AI tools

ChatGPT helped plan scope, inspect the local toolchain, generate source code and test fixtures, troubleshoot extraction and deployment failures, and check compilation/builds. I ran the local workflow and Maven tests, configured the hosting and database accounts and credentials, and manually exercised the eight synthetic scenarios on the hosted application. I am reviewing the implementation and preparing to explain its design decisions. The AI conversation transcript is to be supplied separately if required by the submission instructions.

## What I'd do next with more time

Obtain council answers, integrate supplier IDs and purchase orders, add audit events, improve duplicate matching and review permissions, protect document storage and strengthen the controlled demo for production use. Measure field-level extraction accuracy on a representative approved test set.

## Demo: <link to a 3–5 minute video>

Pending video recording; local and hosted fixture testing is complete.
