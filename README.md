# The Invoice That Almost Got Paid — InvoiceGuard

**SmartDocs Challenge | Rithik S**

InvoiceGuard is an AI-assisted invoice verification prototype designed to help council accounts staff extract, validate and review invoice data before recording an approval.

- [Recorded demonstration](https://drive.google.com/file/d/1lR1uWZDpaVADfBQHYKZQnYa1qi1bQ51a/view?usp=drive_link)
- [Live application](https://invoiceguard-smartdocs.onrender.com)
- [Verification log](docs/VERIFICATION_LOG.md) — eight synthetic invoice scenarios and 22 passing automated tests

The implementation, local testing and hosted demonstration are complete. The hosted application requires reviewer credentials, which are provided separately. No real invoices or payments are involved.

## Problem statement

Council accounts staff need reliable structured invoice data without manually re-entering every document. The verification process must also identify missing information, inconsistent amounts and duplicate submissions. InvoiceGuard combines AI-assisted extraction with deterministic validation and a mandatory comparison against the source document. The application records approval decisions; it does not initiate payments.

## Requirements clarification

The [requirements clarification and assumptions](docs/QUESTIONS_AND_ASSUMPTIONS.md) document records the questions that would be raised with council stakeholders and the working assumptions used for implementation. No customer responses were received.

## Scope and assumptions

The prototype supports English-language invoices in PDF, JPEG and PNG formats, with a maximum file size of 8 MB and one invoice per upload. Validation assumes simple quantity and unit-price line items and a subtotal plus tax equal to the invoice total. The workflow uses fictional data, a single local reviewer role and no payment integration.

## Implementation and local setup

The application consists of a React/Vite frontend and a Spring Boot 4.0.3 (Java 17) REST API, backed by MySQL 8 through Spring Data JPA and Hibernate. The backend sends a small document directly to a configurable Gemini multimodal model, parses JSON to typed Java records and independently validates data using BigDecimal. Original documents and original/current extraction values are stored in MySQL. The clerk can edit fields, see warnings next to affected fields, rotate scanned previews without changing the stored document, revalidate and confirm approval. A SHA-256 file fingerprint and a normalized supplier/invoice fingerprint identify repeat submissions. Unique approval keys provide a database-level safeguard against duplicate approvals.

The processing workflow is:

1. Upload and preserve the original document.
2. Extract printed values into a structured JSON representation using Gemini.
3. Validate required fields, monetary calculations, dates and duplicate identifiers in Java.
4. Present the original document alongside the extracted values for review and correction.
5. Record approval only after validation and explicit reviewer confirmation.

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

If using a pre-existing MySQL server rather than Docker, change DB_URL to its port (usually 3306). Enter the same DB_PASSWORD used when initializing the container. The read commands shown use zsh (macOS). Set a different model name if your account lists a different compatible model. Credentials are supplied through environment variables rather than committed to the repository. If AI extraction is unavailable, the application reports the failure and permits retry or manual review without substituting fabricated values. Do not commit credentials or real invoices.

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

## Verification and testing

The [verification log](docs/VERIFICATION_LOG.md) documents the local API checks, hosted UI observations, initial failures and corrective changes. Java compilation and the frontend production build passed. The final Maven Surefire regression run reported **22 tests, 0 failures, 0 errors and 0 skipped**.

| Test category | Cases |
|---|---:|
| Validation and normalization | 11 |
| Invoice service workflows | 5 |
| Hosted demonstration policy | 6 |
| Total | 22 |

All eight bundled synthetic invoices were exercised locally and on the hosted application:

| Sample | Observed outcome |
|---|---|
| Clean invoice | Approved after human verification |
| Exact duplicate | Duplicate detected; approval blocked |
| Reformatted duplicate | Duplicate detected using normalized business identifiers |
| Incorrect total | Arithmetic discrepancy flagged |
| Missing invoice number | Required-field warning; no number invented |
| Conflicting dates | Earlier due date flagged |
| Multi-page PDF | Values from both pages extracted; review note retained |
| Rotated, low-resolution scan | Values extracted and hosted record approved after review |

Two documents initially encountered extraction failures and recovered after retry or a model change. A hosted fixture allowlist error was corrected and covered by regression testing. The final hosted dashboard showed eight records, two approved and six requiring attention; existing records remained after a redeploy.

These results demonstrate the tested workflows, not general extraction accuracy or production capacity. Hosted results are based on UI evidence; local API checks are documented separately.

To execute the automated tests:

```bash
cd backend
mvn test
```

## Use of AI in development

ChatGPT assisted with requirements planning, toolchain inspection, implementation, test fixture generation, debugging and deployment troubleshooting. I configured the local and hosted environments, managed credentials privately, executed the local workflow and Maven tests, manually verified the eight hosted scenarios, and reviewed the implementation and its design decisions. The recorded demonstration presents the completed workflow. AI-generated extraction is treated as untrusted input; validation and approval remain explicit application responsibilities.

## Future improvements

With additional time, I would prioritize evaluation on a larger, authorized set of unseen invoice layouts; calibrated extraction confidence; improved duplicate matching using verified supplier identifiers and fuzzy matching; and purchase-order reconciliation. Further production-readiness improvements would include individual reviewer roles, detailed audit events, secure document storage, asynchronous processing and integration/end-to-end testing. These are proposed extensions, not implemented features.

## Demonstration

[Watch the recorded project demonstration on Google Drive](https://drive.google.com/file/d/1lR1uWZDpaVADfBQHYKZQnYa1qi1bQ51a/view?usp=drive_link).

[Open the deployed InvoiceGuard application](https://invoiceguard-smartdocs.onrender.com).

The hosted service is a restricted synthetic-data demonstration with shared reviewer access. The recording provides a walkthrough without requiring an additional upload or modification of the shared demonstration records.
