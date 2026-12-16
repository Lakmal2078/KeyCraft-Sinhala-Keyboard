#!/usr/bin/env bash
set -Eeuo pipefail

ROOT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${ROOT_DIR}/.env"

if [[ ! -f "${ENV_FILE}" ]]; then
  printf 'Error: %s not found. Copy .env.example to .env and configure signing values.\n' "${ENV_FILE}" >&2
  exit 1
fi

# .env is a trusted, shell-compatible local file. Do not source files from untrusted locations.
set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

if [[ -z "${RELEASE_KEYSTORE:-}" && -n "${RELEASE_KEYSTORE_BASE64:-}" ]]; then
  umask 077
  temp_key="$(mktemp /tmp/keycraft-signing.XXXXXXXX)"
  trap 'rm -f -- "$temp_key"' EXIT
  printf '%s' "$RELEASE_KEYSTORE_BASE64" | base64 --decode > "$temp_key"
  RELEASE_KEYSTORE="$temp_key"
fi
unset RELEASE_KEYSTORE_BASE64
: "${RELEASE_KEYSTORE:?Missing signing key}"
: "${RELEASE_KEYSTORE_PASSWORD:?Missing RELEASE_KEYSTORE_PASSWORD in .env}"
: "${RELEASE_KEY_ALIAS:?Missing RELEASE_KEY_ALIAS in .env}"
: "${RELEASE_KEY_PASSWORD:?Missing RELEASE_KEY_PASSWORD in .env}"

if [[ "${RELEASE_KEYSTORE}" = /* ]]; then
  KEYSTORE_PATH="${RELEASE_KEYSTORE}"
else
  KEYSTORE_PATH="${ROOT_DIR}/${RELEASE_KEYSTORE}"
fi

if [[ ! -f "${KEYSTORE_PATH}" || ! -r "${KEYSTORE_PATH}" ]]; then
  printf 'Error: release keystore is missing or unreadable: %s\n' "${KEYSTORE_PATH}" >&2
  exit 1
fi

export RELEASE_KEYSTORE="${KEYSTORE_PATH}"
cd "${ROOT_DIR}"
./gradlew clean assembleRelease --no-configuration-cache --no-daemon --max-workers=1
