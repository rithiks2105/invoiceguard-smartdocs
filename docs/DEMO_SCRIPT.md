# Demo guide (3–5 minutes)

Use the running local prototype with synthetic invoices only. Do not display API keys, passwords, Docker logs, or private documents. Record your own narration and explain the decisions in your own words.

| Time | Demonstration | Talking points |
|---|---|---|
| 0:00–0:30 | Queue and dashboard | Council staff manually retype invoices; duplicate payment is the key business risk. AI extracts, Java validates, human confirms. |
| 0:30–1:05 | Approved clean invoice #1 | Side-by-side comparison, fields and two line items, original extraction snapshot, approval immutable and no payment made. |
| 1:05–1:45 | Duplicate records #2 and #3 | Same file fingerprint vs same normalized vendor/invoice number with different document bytes; both blocked. |
| 1:45–2:25 | Records #4 and #5 | Printed wrong total preserved, Java independently detects mismatch. Missing invoice number remains null; don't invent or fill it. |
| 2:25–2:55 | Multipage #7 and scan #8 | Both pages extracted; rotated low-resolution JPEG read. Rotate preview; explain READY is not automatic approval. |
| 2:55–3:30 | Verification log / README | Demonstrate actual evidence, initial provider timeout/503, retry, model switch, limitations; explain that this is not a production payment system. |
| 3:30–4:00 | Architecture and next steps | React, Java Spring Boot, JPA/Hibernate, isolated MySQL Docker, Gemini. No secret in repo; no real council data. Production needs supplier master/PO integration, access controls and robust audit logs. |

If an additional upload is desired, use a fictional fixture and explain that reuploading an existing document is intentionally flagged as a duplicate. Do not delete the existing test records merely to demonstrate a clean upload.
