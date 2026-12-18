#!/usr/bin/env bash
# verify-plugin-stable-manifest.sh - Check a light novel plugin manifest against its APK
#
# Usage: scripts/verify-plugin-stable-manifest.sh <manifest.json> <plugin.apk>
#
# Exits 0 only when:
#   - the manifest parses as JSON,
#   - package_name is xyz.rayniyomi.plugin.lightnovel,
#   - version_code is a whole number,
#   - apk_sha256 is 64 lowercase hex characters,
#   - apk_sha256 equals the SHA-256 of the APK.
# Otherwise it prints the reason and exits non-zero (1 for a failed check, 2 for bad usage).
#
# Used by .github/workflows/plugin_stable_manifest.yml before the manifest is
# copied to the plugin-stable release.
#
# Requires: jq, sha256sum (or shasum)

set -euo pipefail

EXPECTED_PACKAGE="xyz.rayniyomi.plugin.lightnovel"

if [ "$#" -ne 2 ]; then
    echo "Usage: $0 <manifest.json> <plugin.apk>" >&2
    exit 2
fi

MANIFEST="$1"
APK="$2"

fail() {
    echo "FAIL: $1" >&2
    exit 1
}

[ -f "$MANIFEST" ] || fail "manifest not found: $MANIFEST"
[ -f "$APK" ] || fail "APK not found: $APK"

jq -e . "$MANIFEST" > /dev/null 2>&1 || fail "manifest is not valid JSON: $MANIFEST"

PACKAGE=$(jq -r '.package_name // empty' "$MANIFEST")
if [ "$PACKAGE" != "$EXPECTED_PACKAGE" ]; then
    fail "package_name is '$PACKAGE', expected '$EXPECTED_PACKAGE'"
fi

jq -e '.version_code | type == "number" and . == floor and . >= 0' "$MANIFEST" > /dev/null 2>&1 \
    || fail "version_code is not a whole number"

MANIFEST_SHA256=$(jq -r '.apk_sha256 // empty' "$MANIFEST")
if ! grep -Eq '^[0-9a-f]{64}$' <<<"$MANIFEST_SHA256"; then
    fail "apk_sha256 is not 64 lowercase hex characters"
fi

if command -v sha256sum > /dev/null 2>&1; then
    ACTUAL_SHA256=$(sha256sum "$APK" | awk '{ print $1 }')
elif command -v shasum > /dev/null 2>&1; then
    ACTUAL_SHA256=$(shasum -a 256 "$APK" | awk '{ print $1 }')
else
    fail "neither sha256sum nor shasum is available"
fi

if [ "$MANIFEST_SHA256" != "$ACTUAL_SHA256" ]; then
    fail "apk_sha256 does not match the APK (manifest $MANIFEST_SHA256, APK $ACTUAL_SHA256)"
fi

echo "OK: manifest matches the APK (sha256 $ACTUAL_SHA256)"
