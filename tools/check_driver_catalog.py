"""Compare DriverCatalog.java with the authors' GitHub releases: every file still there, same size and SHA-256.

Reads release details only; no driver is downloaded. Run it before each release."""
import json
import re
import sys
import urllib.request
from pathlib import Path

SOURCE = Path(__file__).resolve().parents[1] / "android/src/org/oxideshift/corner/DriverCatalog.java"
ROW = re.compile(r'(?:row|new Entry)\("([^"]+)","([^"]+)","([^"]+)","([^"]+)",\s*(\d+),"([0-9a-f]{64})"')


def main():
    rows = ROW.findall(SOURCE.read_text(encoding="utf-8"))
    releases, bad = {}, 0
    for name, repo, tag, file, size, digest in rows:
        key = repo, tag
        if key not in releases:
            request = urllib.request.Request(f"https://api.github.com/repos/{repo}/releases/tags/{tag}",
                                             headers={"User-Agent": "release-list"})
            try:
                with urllib.request.urlopen(request, timeout=20) as reply:
                    releases[key] = {asset["browser_download_url"]: asset for asset in json.load(reply)["assets"]}
            except OSError as error:
                print(f"{repo} {tag}: {error}")
                releases[key] = {}
        asset = releases[key].get(f"https://github.com/{repo}/releases/download/{tag}/{file}")
        problem = ("missing" if asset is None else "size changed" if asset["size"] != int(size)
                   else "file changed" if asset.get("digest") != "sha256:" + digest else None)
        if problem:
            bad += 1
            print(f"{name}: {problem}")
    print(f"{len(rows)} drivers checked, {bad} problems")
    return 1 if bad or not rows else 0


if __name__ == "__main__":
    sys.exit(main())
