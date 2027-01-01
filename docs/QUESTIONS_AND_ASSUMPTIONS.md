# Questions & Assumptions

These questions remain open for stakeholder clarification. The implementation uses the working assumptions below; no customer responses have been received.

| Question for the council | Working assumption |
|---|---|
| What fields and checks are required before a clerk may approve an invoice? | Supplier, invoice number, dates, currency, line items and consistent amounts; human confirmation. |
| How is a duplicate identified, especially if a supplier sends an invoice in a different format? | Exact bytes or normalized supplier name + invoice number. Block normal approval of detected repeats. |
| Is it permitted to send invoices to an external AI service? What are the data-handling and retention requirements? | Synthetic documents only for this prototype; no real council data is transmitted. |
| Which documents, languages, currencies, tax, rounding and credit-note rules are supported? | English PDF/JPEG/PNG, simple tax-exclusive invoices, one-cent tolerance and no negative credit lines. |
| Should clerks correct values? Who approves and who can override exceptions? | One local clerk role can correct and confirm; exact duplicate approval cannot be overridden. |
| Does invoice approval require matching a purchase order, goods received, or supplier record? | No external data is provided; payment authorization is out of scope. |
| Is concurrent use expected and what system handles actual payment? | Local prototype; transaction and unique approval fingerprint protect the same invoice key, but no payment integration. |
| How long should originals and corrections be retained? | Preserve original and current extraction locally for demonstration; production retention policy pending. |
