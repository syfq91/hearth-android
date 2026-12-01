#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SPEC_PATH="$ROOT_DIR/core-api/openapi/hearth-openapi.json"

if [[ "${1:-}" == "--url" ]]; then
  if [[ -z "${2:-}" ]]; then
    echo "Usage: $0 [--url http://host:port]" >&2
    exit 1
  fi
  echo "Fetching OpenAPI schema from $2/openapi.json..."
  curl -fsSL "${2%/}/openapi.json" -o "$SPEC_PATH"
fi

cd "$ROOT_DIR"
rm -rf core-api/build/generated/openapi
./gradlew :core-api:openApiGenerate --no-daemon
echo "OpenAPI client regenerated into core-api/build/generated/openapi"
