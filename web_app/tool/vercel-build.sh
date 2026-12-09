#!/usr/bin/env bash
set -euo pipefail
export CI=true FLUTTER_SUPPRESS_ANALYTICS=true
sdk="${FLUTTER_SDK:-${TMPDIR:-/tmp}/dinefinder-flutter-3.44.0}"
if [[ ! -x "$sdk/bin/flutter" ]]; then
  git clone --depth 1 --branch 3.44.0 https://github.com/flutter/flutter.git "$sdk"
fi
"$sdk/bin/flutter" build web --release --no-web-resources-cdn
