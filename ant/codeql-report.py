"""Render a local HTML summary of the CodeQL SARIF files passed on the command line."""

import json
import sys
from collections import defaultdict
from html import escape
from pathlib import Path
from urllib.parse import unquote


def source_location(result):
    locations = []
    for location in result.get("locations", []):
        physical = location.get("physicalLocation", {})
        path = unquote(physical.get("artifactLocation", {}).get("uri", ""))
        line = physical.get("region", {}).get("startLine")
        if path:
            locations.append(f"{path}:{line}" if line else path)
    return ", ".join(locations)


def render_language(path):
    groups = defaultdict(list)
    for run in json.loads(path.read_bytes())["runs"]:
        rules = {rule["id"]: rule for rule in run["tool"]["driver"]["rules"]}
        for result in run["results"]:
            rule_id = result["ruleId"]
            rule = rules.get(rule_id, {})
            score = rule.get("properties", {}).get("security-severity")
            title = rule.get("shortDescription", {}).get("text", rule_id)
            groups[(float(score) if score is not None else -1, title, rule_id)].append(
                (source_location(result), result["message"]["text"])
            )

    count = sum(len(rows) for rows in groups.values())
    print(f"<h2>{escape(path.stem)} <small>({count})</small></h2>")
    if not groups:
        print("<p>CodeQL nevrátil žiadne nálezy.</p>")
    for (score, title, rule_id), rows in sorted(groups.items(), key=lambda item: (-item[0][0], item[0][1])):
        rating = f"Skóre {score:g}" if score >= 0 else "Bez skóre"
        print(f"<details><summary>{rating} · {escape(title)} ({len(rows)})</summary>")
        print(f"<p><code>{escape(rule_id)}</code></p><table><tr><th>Súbor a riadok</th><th>Správa CodeQL</th></tr>")
        for location, message in sorted(rows):
            print(f"<tr><td><code>{escape(location)}</code></td><td>{escape(message)}</td></tr>")
        print("</table></details>")


if __name__ == "__main__":
    print("""<!doctype html>
<html lang="sk"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
<title>WebJET CMS – CodeQL</title>
<style>
body { max-width: 76rem; margin: 2rem auto; padding: 0 1rem; font: 1rem/1.5 system-ui, sans-serif; color: #172635 }
details { border-bottom: 1px solid #ccd5dc; padding: .5rem 0 }
summary { cursor: pointer; font-weight: 600 }
table { width: 100%; border-collapse: collapse }
th, td { padding: .5rem; border-bottom: 1px solid #dde3e8; text-align: left; vertical-align: top; overflow-wrap: anywhere }
</style></head><body><main><h1>WebJET CMS – CodeQL</h1>
<p>Rozbaľte pravidlo a zobrazia sa súbory, riadky a správy analyzátora.
Skóre označuje závažnosť pravidla podľa CodeQL.</p>""")
    for filename in sys.argv[1:]:
        render_language(Path(filename))
    print("</main></body></html>")
