"""Run a local MCP stdio smoke test with Python 3.9+ and Java 17."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import threading

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("jar", type=Path)
parser.add_argument("directory", type=Path, help="directory containing shcntx_ru.hbk")
parser.add_argument("--java", default="java")
args = parser.parse_args()
hbk = args.directory / "shcntx_ru.hbk"
digest = hashlib.sha256(hbk.read_bytes()).hexdigest()
proc = subprocess.Popen(
    [args.java, "-Dfile.encoding=UTF-8", "-jar", str(args.jar),
     "--mode", "stdio", "--platform-path", str(args.directory.resolve())],
    stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, encoding="utf-8")
timer = threading.Timer(180, proc.kill)
timer.start()


def rpc(method, params, number=None):
    msg = dict(jsonrpc="2.0", method=method, params=params)
    if number is not None:
        msg["id"] = number
    print(json.dumps(msg), file=proc.stdin, flush=True)
    if number is None:
        return
    for line in proc.stdout:
        reply = json.loads(line)
        if reply.get("id") == number:
            if "error" in reply or reply["result"].get("isError"):
                raise RuntimeError(method + " failed")
            return reply["result"]
    raise RuntimeError("Server exited or timed out")


def call(i, name, **kwargs):
    return rpc("tools/call", dict(name=name, arguments=kwargs), i)["content"][0]["text"]


try:
    server = rpc("initialize", dict(protocolVersion="2024-11-05", capabilities={},
                 clientInfo=dict(name="smoke", version="1")), 1)["serverInfo"]
    rpc("notifications/initialized", {})
    names = {t["name"] for t in rpc("tools/list", {}, 2)["tools"]}
    required = {"search", "info", "getMember", "getMembers", "getConstructors",
                "checkCompatibility", "getIndexInfo"}
    if required - names:
        raise RuntimeError(str(required - names))
    index = json.loads(call(3, "getIndexInfo"))
    if isinstance(index, str):
        index = json.loads(index)
    if index["sha256"].lower() != digest or not index["methods"]:
        raise RuntimeError("Index does not match local HBK")
    if "СтрРазделить" not in call(4, "search", query="СтрРазделить"):
        raise RuntimeError("Global search failed")
    if "Добавить" not in call(5, "getMember", typeName="Массив", memberName="Добавить"):
        raise RuntimeError("Member lookup failed")
    print(server, index["platform"], index["build"], index["methods"], "OK")
finally:
    timer.cancel()
    proc.kill()
    proc.wait()
