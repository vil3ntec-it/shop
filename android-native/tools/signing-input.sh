#!/usr/bin/env bash
# Missing distribution credentials must never turn a check into a release.
set -euo pipefail
: "${GITHUB_ENV:?}" "${GITHUB_OUTPUT:?}" "${RUNNER_TEMP:?}"
umask 077
if [[ -n "${KEYSTORE_B64:-}" ]]; then
  printf '%s' "$KEYSTORE_B64" | base64 -d > "$RUNNER_TEMP/android-distribution.jks"
  echo "TOHID_KEYSTORE=$RUNNER_TEMP/android-distribution.jks" >> "$GITHUB_ENV"
  echo 'distribution=true' >> "$GITHUB_OUTPUT"
  exit 0
fi
if [[ "${STABLE:-}" == true || "${CHANNEL:-}" == stable ]]; then
  echo "::error::Stable signing credentials are missing"
  exit 1
fi
echo "::notice::Verification only. Distribution is disabled without an external signing key."
test_key="$RUNNER_TEMP/check-only.jks"
export CHECK_PASSWORD
CHECK_PASSWORD=$(openssl rand -hex 24)
echo "::add-mask::$CHECK_PASSWORD"
keytool -genkeypair -keystore "$test_key" -storetype JKS -alias check-only \
  -storepass:env CHECK_PASSWORD -keypass:env CHECK_PASSWORD -keyalg RSA -keysize 2048 \
  -dname 'CN=Disposable Build Check' -validity 2 -noprompt
cert=$(keytool -exportcert -keystore "$test_key" -storepass:env CHECK_PASSWORD -alias check-only | sha256sum | cut -d' ' -f1)
{
  echo "TOHID_KEYSTORE=$test_key"
  echo "VERIFY_ONLY_PASSWORD=$CHECK_PASSWORD"
  echo "VERIFY_ONLY_CERT=$cert"
  echo 'PUBLISH=false'
} >> "$GITHUB_ENV"
echo 'distribution=false' >> "$GITHUB_OUTPUT"
