#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running. Open Docker Desktop, wait until the engine is ready, then run this script again."
  exit 1
fi

export DB_URL=jdbc:mysql://127.0.0.1:3307/invoiceguard
export DB_USERNAME=invoiceguard
export PORT=8081

if [[ -z "${DB_PASSWORD:-}" ]]; then
  read -r -s -p "Enter your existing InvoiceGuard database password: " DB_PASSWORD
  echo
fi
if [[ -z "$DB_PASSWORD" ]]; then
  echo "Database password is required."
  exit 1
fi
export DB_PASSWORD

echo "Starting the existing InvoiceGuard database..."
docker compose up -d --wait --wait-timeout 180

# Confirm the password and connection through the published port, if mysql is installed.
if command -v mysql >/dev/null 2>&1; then
  if ! MYSQL_PWD="$DB_PASSWORD" mysql --connect-timeout=5 -h 127.0.0.1 -P 3307 -u "$DB_USERNAME" invoiceguard -e 'SELECT 1' >/dev/null; then
    echo "Unable to connect to InvoiceGuard MySQL. Check that you entered the original project password."
    exit 1
  fi
fi

if command -v nc >/dev/null 2>&1 && nc -z -w 1 127.0.0.1 "$PORT" >/dev/null 2>&1; then
  echo "Port $PORT already has a listener. Stop the previous InvoiceGuard backend or check the port before retrying."
  exit 1
fi

if [[ -z "${GEMINI_API_KEY:-}" ]]; then
  read -r -s -p "Enter Gemini API key (leave blank for manual review only): " GEMINI_API_KEY
  echo
fi
export GEMINI_API_KEY
export GEMINI_MODEL="${GEMINI_MODEL:-gemini-3.5-flash-lite}"

echo "Starting InvoiceGuard backend at http://127.0.0.1:$PORT"
cd backend
exec mvn spring-boot:run
