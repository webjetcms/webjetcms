#!/usr/bin/env bash
set -euo pipefail
umask 077

cd "$(dirname "$0")/.."
repo_root=$(pwd -P)
if ! command -v codeql >/dev/null; then
    echo "Install the CodeQL CLI bundle and add codeql to PATH. See docs/sk/developer/backend/security.md." >&2
    exit 1
fi
if ! command -v python3 >/dev/null; then
    echo "Python 3 is required to generate the HTML report." >&2
    exit 1
fi

work_dir=$(mktemp -d "${TMPDIR:-/tmp}/webjet-codeql.XXXXXX")
trap 'rm -rf "$work_dir"' EXIT
mkdir "$work_dir/source" "$work_dir/reports"

# Scan the current working files, including new sources, without indexing local builds or previous reports.
git ls-files --cached --others --exclude-standard -z |
    while IFS= read -r -d '' file; do
        if [[ -f "$file" && ! -L "$file" ]]; then
            printf '%s\0' "$file"
        fi
    done | tar -cf - --null -T - | tar -xf - -C "$work_dir/source"

for lang in java javascript; do
    database="$work_dir/$lang-db"
    codeql database create "$database" --language="$lang" --build-mode=none --threads=4 \
        --source-root="$work_dir/source"
    codeql database analyze "$database" "codeql/$lang-queries:codeql-suites/$lang-code-scanning.qls" \
        --threads=4 --format=sarifv2.1.0 --output="$work_dir/reports/$lang.sarif"
done

python3 ant/codeql-report.py "$work_dir/reports/java.sarif" "$work_dir/reports/javascript.sarif" \
    > "$work_dir/reports/report.html"
mkdir -p "$repo_root/build/codeql"
report_dir=$(mktemp -d "$repo_root/build/codeql/$(date +%Y%m%d-%H%M%S)-XXXXXX")
mv "$work_dir/reports/"* "$report_dir/"
echo "CodeQL report: $report_dir/report.html"
open "$report_dir/report.html" || echo "Open the report at the path above." >&2
