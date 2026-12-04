#!/usr/bin/env python3
"""Fail a release when the default User-Agent's Chrome major is more than two behind stable.

Fix: bump only the N in `Chrome/N.0.0.0` in NetworkPreferences.defaultUserAgent(). Keep the
rest of the string frozen (UserAgentMetadataTest pins its shape). An unreachable release feed
is a warning, not a failure.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.request
from pathlib import Path

SOURCE = Path("core/common/src/main/java/eu/kanade/tachiyomi/network/NetworkPreferences.kt")
FEED = "https://chromiumdash.appspot.com/fetch_releases?channel=Stable&platform=Android&num=1"
MAX_MAJORS_BEHIND = 2


def shipped_major(source_text: str) -> int:
    match = re.search(r"Chrome/(\d+)\.0\.0\.0", source_text)
    if match is None:
        raise ValueError(f"no Chrome/N.0.0.0 token in {SOURCE}")
    return int(match.group(1))


def stable_major(feed_json: str) -> int:
    return int(json.loads(feed_json)[0]["version"].split(".", 1)[0])


def fetch_feed() -> str | None:
    try:
        with urllib.request.urlopen(FEED, timeout=15) as response:  # noqa: S310
            return response.read().decode("utf-8")
    except OSError as exc:
        print(f"warning: could not read {FEED}: {exc}", file=sys.stderr)
        return None


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--feed-file", type=Path, help="Use a saved feed response instead of the network")
    args = parser.parse_args(argv)

    shipped = shipped_major((args.root / SOURCE).read_text(encoding="utf-8"))
    feed = args.feed_file.read_text(encoding="utf-8") if args.feed_file else fetch_feed()
    if feed is None:
        return 0
    stable = stable_major(feed)
    if stable - shipped > MAX_MAJORS_BEHIND:
        print(
            f"Default user agent ships Chrome/{shipped}, stable Chrome for Android is {stable}. "
            f"Set Chrome/{stable}.0.0.0 in {SOURCE} and add a 'Changed' changelog entry.",
        )
        return 1
    print(f"Default user agent Chrome/{shipped} is within {MAX_MAJORS_BEHIND} majors of stable {stable}.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
