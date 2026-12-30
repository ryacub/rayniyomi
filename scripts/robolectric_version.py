#!/usr/bin/env python3
"""Print the Robolectric version of the version catalog as "version=<version>"."""
import re
import sys
from pathlib import Path

CATALOG = Path(__file__).resolve().parents[1] / "gradle" / "libs.versions.toml"

match = re.search(r'"org\.robolectric:robolectric:([^":]+)"', CATALOG.read_text(encoding="utf-8"))
if match is None:
    sys.exit(f"No org.robolectric:robolectric version in {CATALOG}")
print(f"version={match.group(1)}")
