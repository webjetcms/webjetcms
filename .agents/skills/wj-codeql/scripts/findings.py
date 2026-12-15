#!/usr/bin/env python3
"""Locate the latest WebJET CodeQL report or read results for a reported location."""

import argparse
import json
from pathlib import Path
from urllib.parse import unquote


def latest_report():
    directory = Path("build/codeql")
    if (directory / "report.html").is_file():
        return directory

    # Older runners saved each report in a separate directory.
    reports = (path for path in directory.glob("*/report.html") if path.is_file())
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
            suppressions = result.get("suppressions", [])
            yield {
                "result": index,
                "file": name,
                "region": region,
                "rule": result["ruleId"],
                "message": result["message"]["text"],
                "fingerprints": result.get("partialFingerprints", {}),
                "suppressed": any(
                    s.get("kind") == "inSource" and s.get("status", "accepted") == "accepted"
                    for s in suppressions
                ),
                "suppressions": suppressions,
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
    target = parser.add_mutually_exclusive_group(required=True)
    target.add_argument("source", nargs="?", help="File name or project-relative path, optionally followed by :line")
    target.add_argument("--latest-url", action="store_true", help="Print the latest HTML report's file URL")
    parser.add_argument("--report", type=Path, help="Run directory, defaults to the latest HTML report")
    parser.add_argument("--rule", help="Compare this rule across the entire exact project-relative path")
    args = parser.parse_args()
    if args.latest_url:
        if args.report or args.rule:
            parser.error("--latest-url cannot be combined with --report or --rule")
        try:
            print((latest_report() / "report.html").resolve().as_uri())
        except (OSError, ValueError) as error:
            parser.error(str(error))
        return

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
