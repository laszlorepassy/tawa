"""Serves the trial page on this PC only, at http://localhost:8765. Another port can be given as the argument."""
import sys
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

FOLDER = Path(__file__).resolve().parent.parent / "out" / "web-proba"


class Handler(SimpleHTTPRequestHandler):
    # Not from the registry of Windows, which may have other types for these.
    extensions_map = {
        ".html": "text/html", ".js": "text/javascript", ".mjs": "text/javascript",
        ".wasm": "application/wasm", ".wav": "audio/wav", "": "application/octet-stream",
    }

    def end_headers(self):
        self.send_header("Cache-Control", "no-cache")
        super().end_headers()


port = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
print(f"http://localhost:{port}  (Ctrl+C: stop)", flush=True)
ThreadingHTTPServer(("127.0.0.1", port), partial(Handler, directory=FOLDER)).serve_forever()
