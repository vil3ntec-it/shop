#!/usr/bin/env bash
set -euo pipefail
umask 077
password=$(openssl rand -hex 24)
echo "::add-mask::$password"
keyfile="$RUNNER_TEMP/test-signing.jks"
keytool -genkeypair -keystore "$keyfile" -storetype PKCS12 -alias ci-test \
  -keyalg RSA -keysize 2048 -validity 3 -dname 'CN=Daily Shop CI' \
  -storepass "$password" -keypass "$password"
{
  echo "TOHID_KEYSTORE=$keyfile"
  echo "CI_TEST_STORE_PASSWORD=$password"
  echo "CI_TEST_KEY_ALIAS=ci-test"
} >> "$GITHUB_ENV"
