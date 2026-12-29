#!/usr/bin/env python3
"""
Mytune's music proxy: the app asks for a song's audio here, the server fetches
it and hands the bytes on, so the phone's address never touches YouTube and
no VPN in between matters. Same link and token as the jam's relay
(see SERVIDOR-DEBIAN.md).

    GET /api/stream/<videoId>?q=low|med|high&token=<secret>

Only Python's standard library plus yt-dlp, which does the resolving.
"""
import hmac
import os
import re
import subprocess
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

TOKEN = os.environ.get("MYTUNE_TOKEN", "").strip()
PORT = int(os.environ.get("MYTUNE_PORT", "8000"))
# What each quality asks yt-dlp for: one audio format, the best of its size.
FORMATS = {
    "low": "139/bestaudio[abr<=64]/worstaudio",
    "med": "140/bestaudio[abr<=128]/bestaudio",
    "high": "251/bestaudio",
}
TYPES = {"m4a": "audio/mp4", "webm": "audio/webm", "mp3": "audio/mpeg", "ogg": "audio/ogg"}
VIDEO_ID = re.compile(r"^[A-Za-z0-9_-]{11}$")
# A resolved address goes stale after a few minutes; keep it a little less than that.
KEEP_SECONDS = 8 * 60
cache = {}


def resolve(video_id, quality):
    key = (video_id, quality)
    hit = cache.get(key)
    if hit and hit[2] > time.time():
        return hit
    cmd = [
        "yt-dlp", "-f", FORMATS.get(quality, FORMATS["med"]), "-g",
        "--no-warnings", "--no-playlist", "--no-progress", "--",
        "https://www.youtube.com/watch?v=" + video_id,
    ]
    done = subprocess.run(cmd, capture_output=True, text=True, timeout=60)
    lines = [l.strip() for l in done.stdout.splitlines() if l.strip().startswith("http")]
    if not lines:
        raise LookupError(done.stderr.strip()[-300:] or "yt-dlp gave no address")
    # One audio format prints one address; a combined one prints two, the audio last.
    url = lines[-1]
    low = url.lower()
    ext = "webm" if ("audio/webm" in low or "%2fwebm" in low or "opus" in low) else "m4a"
    hit = (url, ext, time.time() + KEEP_SECONDS)
    if len(cache) > 500:
        cache.clear()
    cache[key] = hit
    return hit


class Handler(BaseHTTPRequestHandler):
    server_version = "mytune-proxy/1.0"

    def log_message(self, fmt, *args):
        if os.environ.get("MYTUNE_QUIET") != "1":
            super().log_message(fmt, *args)

    def _text(self, code, body):
        data = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(data)

    def do_HEAD(self):
        self.do_GET()

    def do_GET(self):
        parts = self.path.split("?", 1)
        path = parts[0].strip("/")
        query = parts[1] if len(parts) > 1 else ""
        params = dict(p.split("=", 1) for p in query.split("&") if "=" in p)
        if not TOKEN or not hmac.compare_digest(params.get("token", ""), TOKEN):
            return self._text(403, "forbidden")
        bits = path.split("/")
        if len(bits) != 3 or bits[0] != "api" or bits[1] != "stream" or not VIDEO_ID.match(bits[2]):
            return self._text(404, "not found")
        video_id = bits[2]
        quality = params.get("q", "med")
        try:
            url, ext, _ = resolve(video_id, quality)
        except LookupError as e:
            return self._text(404, "couldn't resolve: " + str(e))
        except Exception as e:
            return self._text(502, "resolver failed: " + type(e).__name__)
        request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        range_header = self.headers.get("Range")
        if range_header:
            request.add_header("Range", range_header)
        try:
            upstream = urllib.request.urlopen(request, timeout=30)
        except urllib.error.HTTPError as e:
            if e.code != 416:
                cache.pop((video_id, quality), None)
            return self._text(e.code if e.code == 416 else 502, "upstream said " + str(e.code))
        except Exception as e:
            cache.pop((video_id, quality), None)
            return self._text(502, "upstream failed: " + type(e).__name__)
        with upstream:
            self.send_response(upstream.status)
            self.send_header("Content-Type", TYPES.get(ext, "application/octet-stream"))
            for name in ("Content-Length", "Content-Range", "Accept-Ranges", "Last-Modified"):
                value = upstream.headers.get(name)
                if value:
                    self.send_header(name, value)
            self.end_headers()
            if self.command == "HEAD":
                return
            try:
                while True:
                    chunk = upstream.read(64 * 1024)
                    if not chunk:
                        break
                    self.wfile.write(chunk)
            except (BrokenPipeError, ConnectionResetError):
                pass


if __name__ == "__main__":
    if not TOKEN:
        raise SystemExit("MYTUNE_TOKEN is not set: the proxy refuses to run without a token")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
