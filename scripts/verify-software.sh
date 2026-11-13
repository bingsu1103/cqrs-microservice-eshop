#!/usr/bin/env bash
set -euo pipefail

repo_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_dir"

echo "[1/4] Validating local Compose configuration"
docker compose -f compose.local.yml --profile events config --quiet

echo "[2/4] Checking Docker availability"
docker info >/dev/null

echo "[3/4] Running backend tests, real Testcontainers, and JaCoCo gates"
mvn clean verify

echo "[4/4] Running frontend lint, typecheck, tests, coverage, and production build"
npm run web:verify

echo "Automated software verification passed."
echo "Braintree Hosted Fields sandbox E2E remains a separate credential-gated check."
