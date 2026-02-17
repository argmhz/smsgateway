#!/usr/bin/env python3
import argparse
import json
from http.server import BaseHTTPRequestHandler, HTTPServer


class Handler(BaseHTTPRequestHandler):
    """HTTP mock provider for ingest/status/ping."""
    token = None

    def _send(self, code, payload):
        """Sends a JSON response with status code."""
        body = json.dumps(payload).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self):
        """Handles ingest/status POST requests."""
        path = self.path.rstrip("/")
        if path not in ("/ingest", "/status"):
            self._send(404, {"ok": False, "error": "not found"})
            return
        if Handler.token:
            auth = self.headers.get("Authorization", "")
            if auth != f"Bearer {Handler.token}":
                self._send(401, {"ok": False, "error": "unauthorized"})
                return

        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length) if length else b"{}"
        try:
            payload = json.loads(raw.decode("utf-8"))
        except json.JSONDecodeError:
            self._send(400, {"ok": False, "error": "invalid json"})
            return

        print("Received:", payload)
        if path == "/ingest":
            msg_id = f"msg_{int(__import__('time').time())}"
            self._send(200, {"ok": True, "id": msg_id})
        else:
            self._send(200, {"ok": True})

    def do_GET(self):
        """Handles ping GET requests."""
        if self.path.rstrip("/") != "/ping":
            self._send(404, {"ok": False, "error": "not found"})
            return
        if Handler.token:
            auth = self.headers.get("Authorization", "")
            if auth != f"Bearer {Handler.token}":
                self._send(401, {"ok": False, "error": "unauthorized"})
                return
        self._send(200, {"ok": True, "pong": True})

    def log_message(self, fmt, *args):
        """Suppresses default HTTP logging."""
        return


def main():
    """CLI entrypoint for the HTTP mock provider."""
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8081)
    parser.add_argument("--token", default="")
    args = parser.parse_args()

    if args.token:
        Handler.token = args.token

    server = HTTPServer((args.host, args.port), Handler)
    print(f"Mock provider listening on http://{args.host}:{args.port}")
    server.serve_forever()


if __name__ == "__main__":
    main()
