#!/usr/bin/env bash
# Record or verify Roborazzi screenshot baselines (:presentation-core components, :app and
# :presentation-core previews). Needs JDK 21. CI baselines come from Linux: a macOS record can
# differ in pixels. On a CI diff, copy each <name>_actual.png from the
# preview-screenshot-comparisons artifact over <module>/src/test/screenshots/<name>.png.
set -euo pipefail
mode="${1:-}"
case "$mode" in
  record|verify) ;;
  *) echo "usage: $0 record|verify" >&2; exit 2 ;;
esac
cd "$(dirname "$0")/.."
python3 scripts/check_preview_determinism.py
./gradlew :presentation-core:testDebugUnitTest "-Proborazzi.test.$mode=true"
./gradlew :app:testStableDebugUnitTest -Prayniyomi.previewScreenshots=true "-Proborazzi.test.$mode=true" \
  --tests '*RoborazziPreviewParameterizedTests*'
if [ "$mode" = record ]; then
  git status --short -- presentation-core/src/test/screenshots app/src/test/screenshots
fi
