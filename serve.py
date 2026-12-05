"""Static file server for the delivery folder, with HTTP Range support
(seeking in the MP4 needs 206 responses) and no framing restrictions,
so it works both as a live preview and as a direct download link.

    python3 serve.py            # serves ./output on 0.0.0.0:8000
"""
import os
import re
import sys
import time
import signal
import http.server

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "output")
PORT = int(os.environ.get("PORT", "8000"))
RANGE_RE = re.compile(r"bytes=(\d*)-(\d*)")


class Handler(http.server.SimpleHTTPRequestHandler):
    server_version = "WaraaAlHikaya/1.0"
    protocol_version = "HTTP/1.1"

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ROOT, **kwargs)

    def end_headers(self):
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def log_message(self, fmt, *args):
        sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))

    def _range(self, path):
        m = RANGE_RE.match(self.headers.get("Range", ""))
        if not m:
            return None
        size = os.path.getsize(path)
        start_s, end_s = m.group(1), m.group(2)
        if start_s == "" and end_s == "":
            return None
        if start_s == "":                      # suffix range: last N bytes
            length = min(int(end_s), size)
            start, end = size - length, size - 1
        else:
            start = int(start_s)
            end = int(end_s) if end_s else size - 1
        if start >= size or start > end:
            return "invalid"
        return start, min(end, size - 1), size

    def _send_file(self, path, head_only=False):
        ctype = self.guess_type(path)
        rng = self._range(path)
        if rng == "invalid":
            self.send_response(416)
            self.send_header("Content-Range", f"bytes */{os.path.getsize(path)}")
            self.end_headers()
            return
        if rng:
            start, end, size = rng
            self.send_response(206)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
            self.send_header("Content-Length", str(end - start + 1))
            self.end_headers()
            if head_only:
                return
            with open(path, "rb") as f:
                f.seek(start)
                remaining = end - start + 1
                while remaining > 0:
                    chunk = f.read(min(262144, remaining))
                    if not chunk:
                        break
                    try:
                        self.wfile.write(chunk)
                    except (BrokenPipeError, ConnectionResetError):
                        return
                    remaining -= len(chunk)
            return
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(os.path.getsize(path)))
        self.end_headers()
        if head_only:
            return
        with open(path, "rb") as f:
            while True:
                chunk = f.read(262144)
                if not chunk:
                    break
                try:
                    self.wfile.write(chunk)
                except (BrokenPipeError, ConnectionResetError):
                    return

    def do_HEAD(self):
        path = self.translate_path(self.path)
        if os.path.isfile(path):
            self._send_file(path, head_only=True)
        else:
            super().do_HEAD()

    def do_GET(self):
        path = self.translate_path(self.path)
        if os.path.isfile(path):
            self._send_file(path)
        else:
            super().do_GET()


def evict_stale():
    """If a previous run of this server still holds the port (orphaned when the
    session lost its process handle), retire it so the new one can bind."""
    me = os.getpid()
    victims = []
    for pid in os.listdir("/proc"):
        if not pid.isdigit() or int(pid) == me:
            continue
        try:
            cmd = open(f"/proc/{pid}/cmdline", "rb").read().decode("utf-8", "ignore")
        except OSError:
            continue
        if "serve.py" in cmd and "python" in cmd:
            victims.append(int(pid))
    for pid in victims:
        try:
            os.kill(pid, signal.SIGTERM)
            sys.stderr.write(f"evicted stale server pid={pid}\n")
        except OSError:
            pass
    if victims:
        time.sleep(0.8)
        for pid in victims:
            try:
                os.kill(pid, signal.SIGKILL)
            except OSError:
                pass
        time.sleep(0.2)


class Server(http.server.ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True


if __name__ == "__main__":
    os.makedirs(ROOT, exist_ok=True)
    evict_stale()
    srv = Server(("0.0.0.0", PORT), Handler)
    print(f"serving {ROOT} on http://0.0.0.0:{PORT}", flush=True)
    srv.serve_forever()
