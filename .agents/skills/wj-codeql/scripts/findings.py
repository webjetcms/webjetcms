#!/usr/bin/env python3
"""Read WebJET CodeQL results for a reported location or a file and rule."""

import argparse
import json
from pathlib import Path
from urllib.parse import unquote


def latest_report():
    reports = Path("build/codeql").glob("*/report.html")
    latest = max(reports, key=lambda path: path.stat().st_mtime_ns, default=None)
    if latest is None:
        raise ValueError("No report.html in build/codeql")
    return latest.parent


def matching_locations(run, files, line, rule):
    results = run["results"]
    if not isinstance(results, list):
        raise ValueError("Missing or invalid SARIF results")
    for index, result in enumerate(results):
        if rule and result["ruleId"] != rule:
            continue
        if not result["locations"]:
            raise ValueError(f"No location for result {index}")
        for location in result["locations"]:
            physical = location["physicalLocation"]
            name = unquote(physical["artifactLocation"]["uri"])
            region = physical["region"]
            if name not in files or (line and region["startLine"] != line):
                continue
            yield {
                "result": index,
                "file": name,
                "region": region,
                "rule": result["ruleId"],
                "message": result["message"]["text"],
                "fingerprints": result.get("partialFingerprints", {}),
            }


def read_findings(directory, source, line, rule):
    if not (directory / "report.html").is_file():
        raise ValueError(f"Missing report.html in {directory}")

    matches = []
    covered = []
    for language in ("java", "javascript"):
        path = directory / f"{language}.sarif"
        runs = json.loads(path.read_bytes())["runs"]
        if not runs:
            raise ValueError(f"No runs in {path}")
        for run_index, run in enumerate(runs):
            invocations = run.get("invocations", [])
            if not invocations or not all(item.get("executionSuccessful") is True for item in invocations):
                raise ValueError(f"Unconfirmed analysis in {path}")

            if rule and not any(item["id"] == rule for item in run["tool"]["driver"]["rules"]):
                continue
            files = set()
            for artifact in run["artifacts"]:
                name = unquote(artifact["location"]["uri"])
                if name == source or (not rule and "/" not in source and Path(name).name == source):
                    files.add(name)
            if not files:
                continue
            covered.extend(sorted(files))
            for match in matching_locations(run, files, line, rule):
                matches.append({"sarif": path.name, "run": run_index, **match})

    if not covered:
        raise ValueError("Cannot confirm file and requested rule in the same run")
    return {"report": str(directory / "report.html"), "files": covered, "matches": matches}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", help="File name or project-relative path, optionally followed by :line")
    parser.add_argument("--report", type=Path, help="Run directory, defaults to the latest HTML report")
    parser.add_argument("--rule", help="Compare this rule across the entire exact project-relative path")
    args = parser.parse_args()
    source = args.source
    line = None
    if ":" in source:
        source, number = source.rsplit(":", 1)
        if not number.isdecimal() or int(number) < 1:
            parser.error("Expected file:line with a positive line number")
        line = int(number)
    if args.rule and (line or not args.report):
        parser.error("Use --rule with an explicit --report and a path without :line")
    try:
        data = read_findings(args.report or latest_report(), source, line, args.rule)
    except (OSError, ValueError, KeyError, TypeError, AttributeError) as error:
        parser.error(f"Cannot use CodeQL report: {error}")
    print(json.dumps(data, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
