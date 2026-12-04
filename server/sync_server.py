#!/usr/bin/env python3
"""Client-code sync for Division Voter Manager.

One JSON document per client code. Phones send the revision they last saw.
If another phone saved in between, the server returns 409 and the current document.
"""
import json
import os
import re
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(ROOT, "data")
CODE_RE = re.compile(r"^[A-Z0-9]{4,16}$")
LOCK = threading.Lock()
MAX_BODY = 20 * 1024 * 1024


def path_for(code):
    return os.path.join(DATA, code + ".json")


def read_code(code):
    file_path = path_for(code)
    if not os.path.exists(file_path):
        return None
    with open(file_path, "r", encoding="utf-8") as handle:
        return json.load(handle)


def write_code(code, packet):
    os.makedirs(DATA, exist_ok=True)
    temporary = path_for(code) + ".tmp"
    with open(temporary, "w", encoding="utf-8") as handle:
        json.dump(packet, handle, separators=(",", ":"))
    os.replace(temporary, path_for(code))


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        print("%s %s" % (self.command, self.path.split("?")[0]))

    def send_json(self, status, payload):
        raw = json.dumps(payload, separators=(",", ":")).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.end_headers()
        self.wfile.write(raw)

    def do_OPTIONS(self):
        self.send_response(204)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Content-Length", "0")
        self.end_headers()

    def client_code(self):
        parts = self.path.split("?")[0].strip("/").split("/")
        if len(parts) != 2 or parts[0] != "sync":
            return None
        code = parts[1].upper()
        if not CODE_RE.match(code):
            return None
        return code

    def do_GET(self):
        if self.path.split("?")[0] == "/health":
            self.send_json(200, {"ok": True})
            return
        code = self.client_code()
        if not code:
            self.send_json(400, {"error": "bad code"})
            return
        with LOCK:
            packet = read_code(code)
        if packet is None:
            self.send_json(404, {"error": "missing"})
            return
        self.send_json(200, packet)

    def do_POST(self):
        code = self.client_code()
        if not code:
            self.send_json(400, {"error": "bad code"})
            return
        try:
            length = int(self.headers.get("Content-Length") or "0")
        except ValueError:
            self.send_json(400, {"error": "bad length"})
            return
        if length < 0 or length > MAX_BODY:
            self.send_json(413, {"error": "too large"})
            return
        raw = self.rfile.read(length)
        try:
            incoming = json.loads(raw.decode("utf-8"))
            base = int(incoming.get("baseRev") or 0)
            state = incoming["state"]
        except (ValueError, KeyError, TypeError, UnicodeError):
            self.send_json(400, {"error": "bad json"})
            return
        if not isinstance(state, dict):
            self.send_json(400, {"error": "bad state"})
            return
        with LOCK:
            current = read_code(code)
            rev = 0 if current is None else int(current.get("rev") or 0)
            if current is not None and base != rev:
                conflict = current
                saved = None
            else:
                conflict = None
                saved = {"rev": rev + 1, "state": state}
                write_code(code, saved)
        if conflict is not None:
            self.send_json(409, conflict)
            return
        self.send_json(200, saved)


if __name__ == "__main__":
    os.makedirs(DATA, exist_ok=True)
    server = ThreadingHTTPServer(("0.0.0.0", 8787), Handler)
    print("Division Voter sync listening on http://0.0.0.0:8787")
    server.serve_forever()
