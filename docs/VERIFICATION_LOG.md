# Verification Log

Live end-to-end verification was conducted on 31 December 2026 and 1 January 2027 using fictional documents. The eight final API responses are saved in [verification-api-results.json](verification-api-results.json); initial failures and retries are recorded below. This limited fixture set is not a production accuracy benchmark.

## Build checks

| Check | Actual result |
|---|---|
| Maven source and test compilation with Java 17 | Passed using a disposable copy of the local Maven cache. |
| Direct invocation of compiled JUnit test methods (final code) | Passed 16/16, including 11 validation tests and 5 service tests, using a separate scratch runner with Mockito Java agent. This is not a standard Surefire run. |
| Maven Surefire test execution | PASSED on 1 January 2027 at 09:34 IST (user ran `mvn test`; checked both saved Surefire reports). 16 tests, 0 failures, 0 errors, 0 skipped. Initial offline dependency issue resolved when Maven downloaded missing plugins. |
| npm install and Vite production build | Passed using a disposable npm cache and cached packages. |
| MySQL connectivity | Existing MySQL is running on 3306 but root authentication failed. Isolated Docker MySQL 8.4 service on 3307 started successfully (user-provided terminal screenshot: container invoiceguard-db-1, Up (healthy), port 127.0.0.1:3307->3306). Spring Boot subsequently established its Hikari connection to MySQL 8.4.13 at jdbc:mysql://127.0.0.1:3307/invoiceguard; Hibernate initialized and Tomcat started on port 8080 (user-provided startup screenshot). |
| Backend REST API smoke check | GET /api/invoices initially returned an empty JSON array. After shutdown and restart on 1 Jan, port 8081 returned previous records #1–#3 and newly uploaded #4; persistent storage and restart verified. |
| Gemini configuration | API key entered privately by user; successful live Gemini extraction of fixture 01 verified in UI and REST response. |

## Invoice verification

The user uploaded the eight fixtures in numerical order, compared them with the originals, and approved only the clean record after human confirmation. ChatGPT also checked actual REST responses. The exact duplicate reused the provider result, so seven distinct files required AI extraction. The incorrect supplier-printed total was left unresolved and unapproved.

| Fixture | Expected | Actual extraction / status | Errors and how checked |
|---|---|---|---|
| 01-clean.pdf | READY; total 720 GBP | NEEDS_REVIEW; all 8 header fields and 2 line items match (GBP 720). | Gemini explicitly flagged the fictional / not payable watermark. Conservative review status is appropriate, but differs from the initial expected READY. Verified against source and live API response; no extraction errors. User acknowledged the synthetic note, saved/revalidated, and approved the record through the UI. Live API confirmed APPROVED and zero unresolved issues. |
| 02-exact-duplicate.pdf | DUPLICATE | DUPLICATE; original matched invoice #1. | Byte-identical fixture; UI approval disabled and direct API approval request returned HTTP 409. Extraction reused original AI result; no second AI call required. |
| 03-duplicate-reformatted.pdf | DUPLICATE | Initial attempt: FAILED extraction, NEEDS_REVIEW, all fields null. | Safe failure; no values invented and approval blocked. Original error was hidden behind generic message, so exact cause not known; implemented explicit sanitized errors and retry on same unedited record. Retry after backend restart succeeded on the same invoice #3: all eight header fields and both lines correct; preserved printed invoice number inv 1042. Normalized business key matched invoices #1 and #2, status DUPLICATE; approval blocked. Verified in UI and REST response. Original PDF differs by SHA-256. |
| 04-total-mismatch.pdf | NEEDS_REVIEW; printed 750, calculated 720 | NEEDS_REVIEW; AI correctly preserved printed GBP 750 and both lines. | Java independently flagged total: 600 + 120 = 720, not 750; model also flagged discrepancy. Verified against original and live API. Left unapproved because the supplier must clarify the printed amount. |
| 05-missing-number.pdf | NEEDS_REVIEW, number null | Initial attempt: FAILED extraction; timed out. | UI and REST API exposed timeout; all fields null, original preserved, approval blocked. Retry returned Gemini HTTP 503. Switched the configurable default from Gemini 3.8 Flash to Gemini 3.5 Flash-Lite (document extraction and structured JSON support; free tier listed in official docs). Retest using Gemini 3.5 Flash-Lite succeeded; invoiceNumber null, other seven header fields and both line items correct, Java required-field warning, status NEEDS_REVIEW. Verified source and live API. No fabricated invoice number. |
| 06-date-conflict.pdf | NEEDS_REVIEW | NEEDS_REVIEW; issue date 2026-12-20 and due date 2026-12-01 preserved. | All header fields and both line items correct; Java independently warned that due date precedes invoice date. Verified source and live API. |
| 07-multipage.pdf | READY if both pages extracted; total 720 | NEEDS_REVIEW; all header fields and both line items correct. | AI extracted page 1 chairs and page 2 stationery, plus totals on page 2. An informational note about the document spanning two pages triggered conservative review; no financial discrepancies. Verified source and live API. |
| 08-low-resolution-scan.jpg | READY if accurately readable, otherwise NEEDS_REVIEW | READY; all 8 header fields correct, one line Cleaning service, 3 × 80 = 240; total 288 GBP. | Gemini 3.5 Flash-Lite read the rotated low-resolution JPEG without manual rotation. No validation issues; human confirmation remains required. Checked against fixture and REST response. Synthetic watermark was not flagged in this extraction, illustrating that AI notes are inconsistent. |

## Additional workflow checks

| Check | Observed result |
|---|---|
| Unsupported text file upload | HTTP 400: Only PDF, PNG and JPEG documents are supported. |
| Acknowledge clean extraction note, save and revalidate | UI and API confirmed record #1 approved only after human confirmation. |
| Request approval without human confirmation on ready record #8 | HTTP 400: Confirm that you checked the original invoice. Record stayed READY. |
| Edit approved record #1 | HTTP 409: Approved invoices are immutable. |
| Restart backend and database | Records #1–#3 remained, and subsequent uploads worked. |
| Direct approval request on exact duplicate #2 | HTTP 409, rejected; UI and server checks both present. |
| AI unavailability | Observed timeout and HTTP 503 on fixture #5. Safe failure, clear error, no guessed data; retry on alternate model succeeded. |

## Final code review and regression checks (1 January 2027)

- Added five mocked service tests: duplicate file reuses extraction, original normalized duplicate cannot be hidden by editing its invoice number, required confirmation and approved-record immutability, failed extraction retry on the same record, and stale edit rejection.
- Added four validation cases: punctuation-only invoice number, mismatched line amount and subtotal, exact decimal arithmetic, invalid currency.
- Improved duplicate check to include the original extracted business key alongside the current edited key. This intentionally favors blocking a possible duplicate over providing an override. It does not replace an authoritative supplier master or full duplicate reconciliation.
- Added warning styling beside the affected fields and view-only rotation controls for scan previews.
- Java main/test compilation and React production build passed after changes; 16/16 test methods passed directly and subsequently with standard Maven Surefire. The earlier API snapshot represents the tested version before these refinements. Restart and recheck the revised application.

## Remaining limitations / tests

- Verify simultaneous approvals under actual concurrency; uniqueness constraints are implemented but not stress-tested.
- Test a more varied corpus of real layouts under authorized data handling, unreadable scans, multi-currency, discounts, and credits.
- AI notes are not calibrated confidence and may be missing or overly conservative (e.g. synthetic watermark or a two-page document).
- No payment system integration: all approvals are fictional review records only.

## Hosted verification (1 January 2027, IST)

Render Free Docker service deployed at https://invoiceguard-smartdocs.onrender.com with a fresh TiDB Cloud Starter database and reviewer authentication. The first deploy failed because the demo password did not satisfy the minimum-length check; correcting the environment value resolved startup. Evidence here is the user's hosted UI screenshots, not independent cloud API responses.

| Check | Observed result |
|---|---|
| 01-clean.pdf | All eight header fields and both line items matched; synthetic disclaimer required acknowledgment. Approved record #1 after review. |
| 02-exact-duplicate.pdf | DUPLICATE, matched existing invoice #1, UI reported approval blocked. |
| 03-duplicate-reformatted.pdf, initial attempt | Hosted upload rejected by synthetic-only allowlist before AI extraction. A manually copied SHA-256 string omitted characters; verified against both local fixture and committed Git bytes. Corrected the string and added a regression test checking all eight supplied filenames. Fixed in commit 6dd976a and redeployed. |

| 03-duplicate-reformatted.pdf, after redeploy | All fields and both lines extracted; printed number inv 1042 preserved; DUPLICATE shown. Existing records #1 and #2 retained. |
| 04-total-mismatch.pdf | River Maintenance RM-302; printed total 750 GBP retained, Java warning 600 + 120 = 720, not 750. Needs review, unapproved. |
| 05-missing-number.pdf | Civic Equipment; missing invoice number left blank, required-field warning, Needs review, unapproved. |
| 06-date-conflict.pdf | Park Services PS-088; due date 1 December 2026 precedes issue date 20 December 2026. Needs review, unapproved. |
| 07-multipage.pdf | Bridge Repairs BR-220; both line items from two pages and total 720 GBP extracted; AI note about two pages; Needs review. |
| 08-low-resolution-scan.jpg | Harbour Cleaning HC-991; 3 × 80 = 240 GBP, tax 48, total 288. Rotated image extracted correctly; approved after human review. |
| Final dashboard | 8 total, 6 needs attention, 0 ready, 2 approved. |
| Persistence across redeploy | Existing two records remained after deployment of the allowlist fix; new uploads worked. |

Regression: Maven Surefire passed 22 tests, zero failures/errors/skips, with the Mockito agent explicitly supplied in the restricted execution environment.

Not independently verified on the hosted service: direct API approval rejection, unauthenticated access/health responses, rejection of an unrelated synthetic file, concurrent review, and persistence of newly uploaded records across another restart. Local API checks above remain separate. The eight-file sample is not a general extraction accuracy benchmark.
