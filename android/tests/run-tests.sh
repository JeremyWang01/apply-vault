#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [ -x "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ]; then
  CHROME="${CHROME_BIN:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
else
  CHROME="${CHROME_BIN:-$(command -v google-chrome || command -v chromium || true)}"
fi
[ -n "$CHROME" ] && [ -x "$CHROME" ] || { echo "Chrome/Chromium not found; set CHROME_BIN" >&2; exit 2; }

PROFILE="$(mktemp -d "${TMPDIR:-/tmp}/av-autofill-tests.XXXXXX")"
trap 'rm -rf "$PROFILE"' EXIT
OUT="$(mktemp "${TMPDIR:-/tmp}/av-autofill-results.XXXXXX")"
trap 'rm -f "$OUT"; rm -rf "$PROFILE"' EXIT

"$CHROME" --headless=new --disable-gpu --no-sandbox \
  --user-data-dir="$PROFILE" --allow-file-access-from-files \
  --virtual-time-budget=120000 --dump-dom "file://$PWD/autofill-tests.html" \
  > "$OUT" 2> "${OUT}.err"

python3 - "$OUT" <<'PY'
import re, sys
html = open(sys.argv[1], encoding='utf-8').read()
summary = re.search(r'<div id="summary">(.*?)</div>', html, re.S)
text = re.sub(r'<[^>]+>', '', summary.group(1)).strip() if summary else 'no test summary'
print(text[:8000])
ok = re.search(r'PASS (\d+) / (\d+)', text)
if not ok or ok.group(1) != ok.group(2) or 'AUTOFILL TESTS PASSED' not in html:
    print('autofill tests did not pass (see Chrome stderr in the temp path printed on failure).', file=sys.stderr)
    sys.exit(1)
PY
