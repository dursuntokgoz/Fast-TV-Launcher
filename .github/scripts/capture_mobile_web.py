#!/usr/bin/env python3
"""
Capture crisp mobile viewport (390x844 @2x) screenshots of the live
Fast TV Launcher CompanionWebServer (:8787) using headless Chrome CDP.
Zero external Python dependencies (stdlib only).
"""

import base64
import hashlib
import json
import os
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import time
import urllib.request


class CdpClient:
    def __init__(self, ws_url):
        assert ws_url.startswith("ws://"), f"Unexpected WS URL: {ws_url}"
        rest = ws_url[5:]
        host_port, path = rest.split("/", 1)
        path = "/" + path
        if ":" in host_port:
            host, port = host_port.split(":", 1)
            port = int(port)
        else:
            host, port = host_port, 80

        self.sock = socket.create_connection((host, port), timeout=20)
        key = base64.b64encode(os.urandom(16)).decode("ascii")
        req = (
            f"GET {path} HTTP/1.1\r\n"
            f"Host: {host_port}\r\n"
            f"Upgrade: websocket\r\n"
            f"Connection: Upgrade\r\n"
            f"Sec-WebSocket-Key: {key}\r\n"
            f"Sec-WebSocket-Version: 13\r\n\r\n"
        )
        self.sock.sendall(req.encode("ascii"))

        buf = b""
        while b"\r\n\r\n" not in buf:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("WebSocket handshake failed (EOF)")
            buf += chunk
        header, self._extra = buf.split(b"\r\n\r\n", 1)
        if b"101 " not in header.splitlines()[0]:
            raise RuntimeError(f"WebSocket upgrade rejected: {header!r}")

        expected = base64.b64encode(
            hashlib.sha1((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").encode("ascii")).digest()
        ).decode("ascii")
        if expected.encode("ascii") not in header:
            raise RuntimeError("WebSocket accept key mismatch")
        self._id = 0

    def _read_exact(self, n):
        while len(self._extra) < n:
            chunk = self.sock.recv(65536)
            if not chunk:
                raise RuntimeError("WebSocket EOF")
            self._extra += chunk
        out = self._extra[:n]
        self._extra = self._extra[n:]
        return out

    def _send_text(self, text):
        payload = text.encode("utf-8")
        mask = os.urandom(4)
        length = len(payload)
        header = bytearray([0x81])
        if length < 126:
            header.append(0x80 | length)
        elif length < 65536:
            header.append(0x80 | 126)
            header.extend(struct.pack("!H", length))
        else:
            header.append(0x80 | 127)
            header.extend(struct.pack("!Q", length))
        header.extend(mask)
        masked = bytes(b ^ mask[i & 3] for i, b in enumerate(payload))
        self.sock.sendall(bytes(header) + masked)

    def _recv_frame(self):
        while True:
            b1, b2 = self._read_exact(2)
            opcode = b1 & 0x0F
            masked = (b2 & 0x80) != 0
            length = b2 & 0x7F
            if length == 126:
                length = struct.unpack("!H", self._read_exact(2))[0]
            elif length == 127:
                length = struct.unpack("!Q", self._read_exact(8))[0]
            mask = self._read_exact(4) if masked else None
            payload = self._read_exact(length)
            if mask:
                payload = bytes(b ^ mask[i & 3] for i, b in enumerate(payload))
            if opcode == 0x8:
                raise RuntimeError("WebSocket closed by browser")
            if opcode == 0x9:  # ping -> pong
                self.sock.sendall(bytes([0x8A, 0x80]) + os.urandom(4))
                continue
            if opcode == 0x1:
                return payload.decode("utf-8")

    def call(self, method, params=None):
        self._id += 1
        msg_id = self._id
        self._send_text(json.dumps({"id": msg_id, "method": method, "params": params or {}}))
        while True:
            raw = self._recv_frame()
            msg = json.loads(raw)
            if msg.get("id") == msg_id:
                if "error" in msg:
                    raise RuntimeError(f"CDP {method} error: {msg['error']}")
                return msg.get("result", {})

    def close(self):
        try:
            self.sock.close()
        except Exception:
            pass


def find_chrome():
    for cand in ("google-chrome", "google-chrome-stable", "chromium-browser", "chromium"):
        p = shutil.which(cand)
        if p:
            return p
    raise RuntimeError("No Chrome/Chromium binary found on runner")


def wait_for_cdp(port, timeout=15.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        try:
            with urllib.request.urlopen(f"http://127.0.0.1:{port}/json/list", timeout=2) as r:
                targets = json.loads(r.read().decode("utf-8"))
                for t in targets:
                    if t.get("type") == "page" and t.get("webSocketDebuggerUrl"):
                        return t["webSocketDebuggerUrl"]
        except Exception:
            time.sleep(0.25)
    raise RuntimeError("Timed out waiting for Chrome CDP endpoint")


def save_screenshot(cdp, path):
    res = cdp.call("Page.captureScreenshot", {"format": "png", "fromSurface": True})
    data = base64.b64decode(res["data"])
    with open(path, "wb") as f:
        f.write(data)
    assert len(data) > 5000, f"Screenshot too small ({len(data)} bytes): {path}"
    print(f"CAPTURED MOBILE WEB SCREENSHOT: {path} ({len(data)} bytes)")


def eval_js(cdp, expr):
    res = cdp.call("Runtime.evaluate", {"expression": expr, "returnByValue": True})
    return res.get("result", {}).get("value")


def main():
    if len(sys.argv) < 2:
        sys.exit("Usage: capture_mobile_web.py <4-digit-pin> [base_url] [out_dir]")
    pin = sys.argv[1].strip()
    base_url = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:8787/"
    out_dir = sys.argv[3] if len(sys.argv) > 3 else "screenshots"
    os.makedirs(out_dir, exist_ok=True)

    chrome_bin = find_chrome()
    port = 9229
    profile_dir = tempfile.mkdtemp(prefix="ftl_mobile_chrome_")
    proc = subprocess.Popen(
        [
            chrome_bin,
            "--headless=new",
            "--no-sandbox",
            "--disable-gpu",
            "--disable-dev-shm-usage",
            "--hide-scrollbars",
            f"--remote-debugging-port={port}",
            f"--user-data-dir={profile_dir}",
            "about:blank",
        ],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    cdp = None
    try:
        ws_url = wait_for_cdp(port)
        cdp = CdpClient(ws_url)
        cdp.call("Page.enable")
        cdp.call("Runtime.enable")
        cdp.call(
            "Emulation.setDeviceMetricsOverride",
            {
                "width": 390,
                "height": 844,
                "deviceScaleFactor": 2,
                "mobile": True,
            },
        )

        # 1. PIN Gate Screen
        cdp.call("Page.navigate", {"url": base_url})
        time.sleep(1.2)
        eval_js(cdp, "document.getElementById('pin').value = '';")
        time.sleep(0.3)
        save_screenshot(cdp, os.path.join(out_dir, "stage28_mobile_web_pin.png"))

        # 2. Authenticate with live PIN -> IPTV tab (shows active 6-channel pill)
        eval_js(
            cdp,
            f"document.getElementById('pin').value = {json.dumps(pin)};"
            "document.getElementById('btnConnect').click();",
        )
        for _ in range(25):
            ready = eval_js(
                cdp,
                "!document.getElementById('panel').classList.contains('hid') && "
                "document.getElementById('iptvMeta').textContent.trim().length > 1",
            )
            if ready:
                break
            time.sleep(0.25)
        # Pre-fill the example M3U8 URL so the IPTV form looks realistic in the screenshot
        eval_js(
            cdp,
            "document.getElementById('iptvUrl').value = 'http://192.168.1.50:8080/playlist.m3u8';",
        )
        time.sleep(0.4)
        save_screenshot(cdp, os.path.join(out_dir, "stage28_mobile_web_iptv.png"))

        # 3. Apps tab (shows search input + TV app list including IPTV Kanalları)
        eval_js(cdp, "document.getElementById('tabApps').click();")
        time.sleep(0.5)
        save_screenshot(cdp, os.path.join(out_dir, "stage28_mobile_web_apps.png"))

        # 4. Tools tab (shows RAM boost, JSON backup & wallpaper upload dropzone)
        eval_js(cdp, "document.getElementById('tabTools').click();")
        time.sleep(0.5)
        save_screenshot(cdp, os.path.join(out_dir, "stage28_mobile_web_tools.png"))
    finally:
        if cdp:
            cdp.close()
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except Exception:
            proc.kill()
        shutil.rmtree(profile_dir, ignore_errors=True)


if __name__ == "__main__":
    main()
