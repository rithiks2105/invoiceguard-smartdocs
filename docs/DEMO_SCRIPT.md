# Demo guide (3–5 minutes)

Use the deployed prototype (or the running local prototype as a fallback) with synthetic invoices only. Do not display API keys, passwords, Docker logs, or private documents. Record your own narration and explain the decisions in your own words.

| Time | Demonstration | Talking points |
|---|---|---|
| 0:00–0:30 | Queue and dashboard | Council staff manually retype invoices; duplicate payment is the key business risk. AI extracts, Java validates, human confirms. |
| 0:30–1:05 | Approved clean invoice #1 | Side-by-side comparison, fields and two line items, original extraction snapshot, approval immutable and no payment made. |
| 1:05–1:45 | 02-exact-duplicate and 03-duplicate-reformatted | Same file fingerprint vs same normalized vendor/invoice number with different document bytes; both blocked. |
| 1:45–2:25 | 04-total-mismatch and 05-missing-number | Printed wrong total preserved, Java independently detects mismatch. Missing invoice number remains null; don't invent or fill it. |
| 2:25–2:55 | 07-multipage and 08-low-resolution-scan | Both pages extracted; rotated low-resolution JPEG read. Rotate preview; explain READY is not automatic approval. Hosted scan record was manually approved. |
| 2:55–3:30 | Verification log / README | Demonstrate actual evidence, 22 passing tests, initial provider timeout/503, retry, model switch and corrected hosted file allowlist; explain that this is not a production payment system. |
| 3:30–4:00 | Architecture and next steps | React, Java Spring Boot, JPA/Hibernate, isolated local MySQL Docker, hosted Render/TiDB, Gemini. No secret in repo; no real council data. Production needs supplier master/PO integration, access controls and robust audit logs. |

If an additional upload is desired, use a fictional fixture and explain that reuploading an existing document is intentionally flagged as a duplicate. Do not delete the existing test records merely to demonstrate a clean upload.
