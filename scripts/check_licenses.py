"""Run from the repository root with the path to the executable Standard JAR."""
import hashlib
import json
from pathlib import Path
import sys
import zipfile


def digest(data):
    return hashlib.sha256(data).hexdigest()


with zipfile.ZipFile(sys.argv[1]) as archive:
    manifest = json.loads(Path("licenses/components.json").read_text("utf8"))
    libs = {Path(n).name: digest(archive.read(n)) for n in archive.namelist()
            if n.startswith("BOOT-INF/lib/") and n.endswith(".jar")}
    loader = {n: digest(archive.read(n)) for n in archive.namelist()
              if n.startswith("org/") and n.endswith(".class")}
    if libs != {k: v["sha256"] for k, v in manifest["libraries"].items()}:
        raise SystemExit("Library list or SHA-256 mismatch")
    if loader != manifest["loaderClasses"]:
        raise SystemExit("Loader mismatch")
    docs = [Path(p) for p in ("LICENSE", "NOTICE.md", "SOURCES.md",
                              "THIRD-PARTY-NOTICES.md", "DEPENDENCIES.md")]
    docs.extend(p for p in Path("licenses").rglob("*") if p.is_file())
    for path in docs:
        if archive.read("META-INF/" + path.as_posix()) != path.read_bytes():
            raise SystemExit(f"Document differs: {path}")
    print(f"Verified {len(libs)} libraries, {len(loader)} classes, {len(docs)} documents")
