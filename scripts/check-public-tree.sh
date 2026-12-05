#!/usr/bin/env bash
# Verhindert, dass interne oder sensible Dateien öffentlich versioniert werden.
# Prüft den Git-Index (CI: nach checkout; lokal: .githooks/pre-commit). Exit 1 bei Fund.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

forbidden_paths='^(CLAUDE\.md|AGENTS\.md|MASTERPLAN\.md|PROJECT_STATUS_REPORT\.md|DECISIONS\.md|\.claude/|\.internal/|\.qa/|\.scratch/|tmp/)'
# Zugangsdaten-Dateien in beliebiger Tiefe (.env.example bleibt erlaubt)
forbidden_names='(^|/)(local\.properties|secrets\.properties|signing\.properties|keystore\.properties|google-services\.json|\.env|\.env\.(local|production|development|test)|id_(rsa|dsa|ecdsa|ed25519))$'
forbidden_ext='\.(jks|keystore|p12|pfx|pem|key|kdbx|m3u|m3u8|hprof|apk|aab|dll|so|dylib|exe|msi|7z|deb|rpm|zst|AppImage|aar)$'

fail=0
while IFS= read -r f; do
  if [[ "$f" =~ $forbidden_paths ]] || [[ "$f" =~ $forbidden_names ]] || [[ "$f" =~ $forbidden_ext ]]; then
    echo "::error file=$f::Interne oder sensible Datei ist versioniert: $f"
    fail=1
  fi
done < <(git ls-files --cached)

# Private Schlüssel im Inhalt (unabhängig vom Dateinamen)
if git grep -I -l -E -e '-----BEGIN ([A-Z]+ )?PRIVATE KEY( BLOCK)?-----' -- . >/dev/null 2>&1; then
  git grep -I -l -E -e '-----BEGIN ([A-Z]+ )?PRIVATE KEY( BLOCK)?-----' -- . | sed 's/^/::error::Privater Schlüssel in /'
  fail=1
fi

[ "$fail" -eq 0 ] && echo "Öffentlicher Dateibestand ok ($(git ls-files | wc -l) Dateien)."
exit "$fail"
