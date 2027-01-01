# Hosted demo deployment (Render + TiDB Cloud Starter)

This is a constrained review prototype, not a production payment system. Local Docker MySQL remains the default for development. The cloud database is a fresh, independent MySQL-compatible TiDB instance; local invoice records are not migrated.

## 1. Create the cloud database

1. Sign in at https://tidbcloud.com/ and create a MySQL-compatible **Starter** instance on the free quota. Do not enable paid upgrades or automatic spending.
2. Use the Connect panel to obtain the public endpoint host, port, and full prefixed username. Set a dedicated strong database password.
3. Use the provider's SQL editor to execute `CREATE DATABASE IF NOT EXISTS invoiceguard;`.
4. Keep the password private. The JDBC URL is `jdbc:mysql://HOST:4000/invoiceguard?sslMode=VERIFY_IDENTITY` (replace host and port with the exact values from Connect). TLS hostname validation requires a trusted server certificate; do not disable certificate verification if a connection fails.

## 2. Deploy the application

1. Sign in at https://dashboard.render.com/ and connect the GitHub repository `rithiks2105/invoiceguard-smartdocs`.
2. Create a Blueprint using the repository's `render.yaml` or a Web Service with the Docker runtime, branch main, root Dockerfile, Free instance and health check path `/health`.
3. In environment settings set the following (never commit secrets or share screenshots of values):

| Name | Value |
| --- | --- |
| DB_URL | TLS JDBC URL from step 1 |
| DB_USERNAME | Full TiDB username |
| DB_PASSWORD | TiDB password |
| GEMINI_API_KEY | Your API key, preferably dedicated to this demo with free quota and no billing |
| GEMINI_MODEL | gemini-3.5-flash-lite (or verified supported model) |
| DEMO_MODE | true |
| DEMO_ACCESS_PASSWORD | New random password, at least 16 characters |
| DB_POOL_SIZE | 3 |

Render sets PORT; the container listens on all interfaces. Do not override the host binding. The browser user is `reviewer`; give the demo access password to the hiring team privately (not in this GitHub repository). Only the seven distinct supplied document hashes are accepted, covering all eight sample filenames. The process limits uploads/retries to 40 per instance lifetime; restarts reset this guard, and provider quotas still apply. Demo approval/edit history is shared across reviewers. Never type actual supplier details into it.

## 3. Live deployment and verification

The service is live at https://invoiceguard-smartdocs.onrender.com. All eight supplied fixtures were exercised on 1 January 2027. The final hosted screenshot shows 8 total records, 6 needing attention and 2 approved. Previous records persisted across the redeploy. See [Verification Log](VERIFICATION_LOG.md) for observed results and remaining checks.

### Verification checklist

- Check deploy logs: successful application startup, database connection, health checks.
- Verify `/health` returns ok, and `/` requires the reviewer login.
- Log in and upload the clean sample and the exact duplicate. Compare against the source and check approval blocking. Verify an unrelated synthetic file is rejected.
- Refresh and verify records persisted. Check the cloud logs do not expose credentials.
- The README includes the live application URL and recorded demonstration. If the hosted application is temporarily unavailable, refer to the recording and documented local verification.

Free web services may sleep/restart; expect cold starts. Render's filesystem is ephemeral; storing originals and structured data in the remote database preserves them across restarts. TiDB Starter has usage quotas and is MySQL-compatible, not identical to MySQL 8. The eight-fixture hosted UI workflow is verified; this does not establish production compatibility or load capacity. No real invoices, production credentials, or payments.

References: https://render.com/docs/free · https://render.com/docs/docker · https://docs.pingcap.com/tidbcloud/serverless-limitations/ · https://docs.pingcap.com/tidbcloud/mysql-compatibility/
