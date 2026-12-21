"""Check committed history for platform artifacts and unexpected binaries (Python 3.9+)."""
import hashlib
from pathlib import PurePosixPath
import subprocess

WRAPPER = "gradle/wrapper/gradle-wrapper.jar"
SHA256 = "d3b261c2820e9e3d8d639ed084900f11f4a86050a8f83342ade7b6bc9b0d2bdd"
DENY = {".hbk", ".htm", ".html", ".epf", ".erf", ".cf", ".cfe", ".dt",
        ".1cd", ".zip", ".jar", ".log", ".mxl", ".chm", ".7z", ".rar"}


def git(*args):
    return subprocess.check_output(["git", *args])


def main():
    if git("rev-parse", "--is-shallow-repository").strip() != b"false":
        raise SystemExit("Full history required")
    commits = git("rev-list", "--all").splitlines()
    if not commits:
        raise SystemExit("No commits to check")
    checked = set()
    for commit in commits:
        for record in git("ls-tree", "-rz", commit.decode()).split(b"\0")[:-1]:
            header, raw = record.split(b"\t", 1)
            mode, kind, oid = header.decode().split()
            path = raw.decode()
            if (oid, path) in checked:
                continue
            checked.add((oid, path))
            if kind != "blob" or mode not in {"100644", "100755"}:
                raise SystemExit(f"Review special entry {path} at {oid}")
            data = git("cat-file", "blob", oid)
            if path == WRAPPER and hashlib.sha256(data).hexdigest() == SHA256:
                continue
            if (DENY.intersection(PurePosixPath(path.lower()).suffixes)
                    or b"\0" in data or data.startswith(b"PK\x03\x04")):
                raise SystemExit(f"Review artifact {path} at {oid}")
            data.decode("utf-8")
    print(f"Checked {len(commits)} commits, {len(checked)} file versions")


if __name__ == "__main__":
    main()
