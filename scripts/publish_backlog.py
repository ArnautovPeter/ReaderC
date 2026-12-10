#!/usr/bin/env python3
"""Publish the reviewed backlog using the current terminal's gh authentication."""

import json
import re
import subprocess
from pathlib import Path


REPOSITORY = "ArnautovPeter/ReaderC"
ROOT = Path(__file__).resolve().parents[1]


def api(path, payload=None):
    command = ["gh", "api", path]
    if payload is not None:
        command.extend(["--method", "POST", "--input", "-"])
    result = subprocess.run(
        command,
        input=json.dumps(payload) if payload is not None else None,
        text=True,
        capture_output=True,
        check=False,
    )
    if result.returncode:
        raise RuntimeError(result.stderr.strip() or "GitHub request failed")
    return json.loads(result.stdout)


def collection(resource):
    items = []
    page = 1
    while True:
        batch = api(
            f"repos/{REPOSITORY}/{resource}?state=all&per_page=100&page={page}"
        )
        items.extend(batch)
        if len(batch) < 100:
            return items
        page += 1


def parse_backlog():
    source = (ROOT / "docs/BACKLOG.md").read_text()
    milestones = []
    tasks = []
    for section in re.split(r"(?=^## )", source, flags=re.MULTILINE):
        header = re.match(r"## (M\d+) — (.+)\n", section)
        if not header:
            continue
        milestone_id, title = header.groups()
        description = section[header.end():].split("### ", 1)[0].strip()
        milestones.append((milestone_id, title, description))
        for match in re.finditer(
            r"^### (T\d+) — ([^\n]+)\n(.*?)(?=^### |\Z)",
            section,
            flags=re.MULTILINE | re.DOTALL,
        ):
            task_id, task_title, body = match.groups()
            tasks.append((milestone_id, task_id, task_title, body.strip()))
    if len(milestones) != 2 or len(tasks) != 13:
        raise ValueError("Expected the reviewed 2 milestones and 13 tasks; review the parser/backlog before publishing")
    return milestones, tasks


def main():
    milestones, tasks = parse_backlog()
    repository = api(f"repos/{REPOSITORY}")
    if not repository.get("has_issues"):
        raise RuntimeError("Repository issues are disabled; enable them before publishing")
    existing_milestones = collection("milestones")
    existing_issues = [item for item in collection("issues") if "pull_request" not in item]
    milestone_numbers = {}
    for milestone_id, title, description in milestones:
        full_title = f"{milestone_id} — {title}"
        matches = [item for item in existing_milestones if item["title"] == full_title]
        if len(matches) > 1:
            raise RuntimeError(f"Multiple matching milestones: {full_title}")
        item = matches[0] if matches else api(
            f"repos/{REPOSITORY}/milestones",
            {"title": full_title, "description": description},
        )
        milestone_numbers[milestone_id] = item["number"]
        print(item["html_url"], flush=True)
    for milestone_id, task_id, title, body in tasks:
        full_title = f"{task_id} — {title}"
        matches = [item for item in existing_issues if item["title"] == full_title]
        if len(matches) > 1:
            raise RuntimeError(f"Multiple matching issues: {full_title}")
        if matches:
            item = matches[0]
            existing_milestone = item.get("milestone") or {}
            if existing_milestone.get("number") != milestone_numbers[milestone_id]:
                raise RuntimeError(f"Existing issue has a different milestone: {full_title}; review manually")
        else:
            item = api(
                f"repos/{REPOSITORY}/issues",
                {
                    "title": full_title,
                    "body": "Follow the repository's AGENTS.md. Task IDs refer to issue title prefixes.\n\n" + body,
                    "milestone": milestone_numbers[milestone_id],
                },
            )
        print(item["html_url"], flush=True)
    print("Published or verified all 2 milestones and 13 issues. Existing entries were not overwritten.")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, ValueError, OSError, KeyError) as error:
        raise SystemExit(str(error)) from error
