"""Render a local HTML summary of the CodeQL SARIF files passed on the command line."""

import argparse
import json
import re
from collections import defaultdict
from html import escape
from itertools import islice
from pathlib import Path
from urllib.parse import unquote


def source_locations(result):
    for location in result.get("locations", []):
        physical = location.get("physicalLocation", {})
        path = unquote(physical.get("artifactLocation", {}).get("uri", ""))
        line = physical.get("region", {}).get("startLine")
        if path:
            yield path, line


def suppression_reason(source_root, locations, rule_id):
    # CodeQL marks in-source suppressions in SARIF but omits the comment text.
    for path, line in locations:
        if not line or line < 2:
            continue
        try:
            source = (source_root / path).resolve()
            if source_root not in source.parents or not source.is_file():
                continue
            with source.open(encoding="utf-8", errors="replace") as stream:
                comment = next(islice(stream, line - 2, line - 1), "")
        except (OSError, ValueError):
            continue
        match = re.match(rf"\s*//\s*codeql\s*\[{re.escape(rule_id)}\]\s*(.*)", comment, re.IGNORECASE)
        if match and match[1].strip():
            return match[1].strip()
    return "Vysvetlenie nie je k dispozícii."


def rule_order(item):
    score, title, rule_id = item[0]
    return -score, title, rule_id


def rule_label(score, title):
    rating = f"Skóre {score:g}" if score >= 0 else "Bez skóre"
    return f"{rating} · {escape(title)}"


def render_suppressed(rows):
    print(f'<details class="exceptions"><summary>Výnimky v zdrojovom kóde ({len(rows)})</summary>')
    print("<table><tr><th>Pravidlo</th><th>Súbor a riadok</th><th>Správa CodeQL a dôvod výnimky</th></tr>")
    for (score, title, rule_id), location, message, reason in sorted(rows, key=rule_order):
        print(f"<tr><td>{rule_label(score, title)}<br><code>{escape(rule_id)}</code></td>"
              f"<td><code>{escape(location)}</code></td>"
              f"<td>{escape(message)}<p><strong>Dôvod výnimky</strong><br>{escape(reason)}</p></td></tr>")
    print("</table></details>")


def render_language(path, source_root):
    groups = defaultdict(list)
    suppressed = []
    for run in json.loads(path.read_bytes())["runs"]:
        rules = {rule["id"]: rule for rule in run["tool"]["driver"]["rules"]}
        for result in run["results"]:
            rule_id = result["ruleId"]
            rule = rules.get(rule_id, {})
            score = rule.get("properties", {}).get("security-severity")
            title = rule.get("shortDescription", {}).get("text", rule_id)
            group = (float(score) if score is not None else -1, title, rule_id)
            locations = list(source_locations(result))
            location = ", ".join(f"{name}:{line}" if line else name for name, line in locations)
            message = result["message"]["text"]
            if any(s.get("kind") == "inSource" and s.get("status", "accepted") == "accepted"
                   for s in result.get("suppressions", [])):
                reason = suppression_reason(source_root, locations, rule_id)
                suppressed.append((group, location, message, reason))
            else:
                groups[group].append((location, message))

    count = sum(len(rows) for rows in groups.values())
    print(f"<h2>{escape(path.stem)} <small>Aktívne nálezy ({count})</small></h2>")
    if suppressed:
        render_suppressed(suppressed)
    if not groups:
        print("<p>Žiadne aktívne nálezy.</p>")
    for (score, title, rule_id), rows in sorted(groups.items(), key=rule_order):
        print(f"<details><summary>{rule_label(score, title)} ({len(rows)})</summary>")
        print(f"<p><code>{escape(rule_id)}</code></p><table><tr><th>Súbor a riadok</th><th>Správa CodeQL</th></tr>")
        for location, message in sorted(rows):
            print(f"<tr><td><code>{escape(location)}</code></td><td>{escape(message)}</td></tr>")
        print("</table></details>")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source-root", type=Path, default=Path.cwd())
    parser.add_argument("reports", type=Path, nargs="+")
    args = parser.parse_args()
    print("""<!doctype html>
<html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
<title>WebJET CMS – CodeQL</title>
<style>
body { max-width: 76rem; margin: 2rem auto; padding: 0 1rem; font: 1rem/1.5 system-ui, sans-serif; color: #172635 }
h2 small { margin-left: .5rem; color: #465d70; font-size: 1rem }
details { border-bottom: 1px solid #ccd5dc; padding: .5rem 0 }
.exceptions { padding: .75rem; background: #f0f5f8; border-left: .25rem solid #53758c }
.exceptions td p { margin: .75rem 0 0 }
summary { cursor: pointer; font-weight: 600 }
table { width: 100%; border-collapse: collapse }
th, td { padding: .5rem; border-bottom: 1px solid #dde3e8; text-align: left; vertical-align: top; overflow-wrap: anywhere }
</style></head><body><main><h1>WebJET CMS – CodeQL</h1>
<p>Rozbaľte pravidlo a zobrazia sa súbory, riadky a správy analyzátora.
Skóre označuje závažnosť pravidla podľa CodeQL.</p>""")
    for path in args.reports:
        render_language(path, args.source_root.resolve())
    print("</main></body></html>")
