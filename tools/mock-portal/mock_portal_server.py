#!/usr/bin/env python3
"""Standalone mock captive portal server for local CampusConnect testing.

Supports:
1. Successful authentication (flips /generate_204 from 302 -> 204)
2. Invalid credentials
3. Multi-hop redirects (/redirect-start -> /login)
4. Delayed responses (?delay=2.0)
5. Session expiration (TTL or POST /admin/expire)
6. Network errors (?scenario=error -> HTTP 500)
7. Unsupported form layouts (?scenario=unsupported -> CAPTCHA page)
"""

import argparse
import html
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, urlparse


class PortalState:
    def __init__(self, valid_user: str, valid_pass: str, session_ttl: int):
        self.valid_user = valid_user
        self.valid_pass = valid_pass
        self.session_ttl = session_ttl
        self.authenticated_until = 0.0
        self.scenario_override = None

    def is_authenticated(self) -> bool:
        return time.time() < self.authenticated_until


def make_handler(state: PortalState):
    class MockPortalHandler(BaseHTTPRequestHandler):
        def _apply_delay(self, query: dict):
            delay_vals = query.get("delay")
            if delay_vals:
                try:
                    time.sleep(min(float(delay_vals[0]), 30.0))
                except ValueError:
                    pass

        def do_GET(self):
            parsed = urlparse(self.path)
            query = parse_qs(parsed.query)
            self._apply_delay(query)

            scenario = query.get("scenario", [state.scenario_override])[0]
            if scenario == "error":
                self.send_error(500, "Simulated portal internal error")
                return

            if parsed.path == "/generate_204":
                if state.is_authenticated():
                    self.send_response(204)
                    self.end_headers()
                else:
                    self.send_response(302)
                    self.send_header("Location", "/login")
                    self.end_headers()
                return

            if parsed.path == "/redirect-start":
                self.send_response(302)
                self.send_header("Location", "/login")
                self.end_headers()
                return

            if parsed.path == "/login" or parsed.path == "/":
                if scenario == "unsupported":
                    self._send_html(
                        200,
                        "<html><body><h2>Verification Required</h2>"
                        "<p>Please complete the security CAPTCHA challenge.</p>"
                        "<div>CAPTCHA_WIDGET_REQUIRED</div></body></html>",
                    )
                    return

                if state.is_authenticated():
                    self._send_html(
                        200,
                        "<html><body><h2>Already Logged In</h2>"
                        "<p>You are signed in. Internet access granted.</p></body></html>",
                    )
                    return

                self._send_html(
                    200,
                    """<!DOCTYPE html>
<html>
<head><title>Campus Wi-Fi Portal</title></head>
<body>
  <h2>Campus Wi-Fi Sign In</h2>
  <form method="POST" action="/login">
    <input type="hidden" name="mode" value="191" />
    <label>Username <input type="text" name="username" id="username" /></label><br/>
    <label>Password <input type="password" name="password" id="password" /></label><br/>
    <button type="submit" id="loginbutton">Sign In</button>
  </form>
</body>
</html>""",
                )
                return

            self.send_error(404, "Not Found")

        def do_POST(self):
            parsed = urlparse(self.path)
            query = parse_qs(parsed.query)
            self._apply_delay(query)

            if parsed.path == "/admin/expire":
                state.authenticated_until = 0.0
                self._send_html(200, "Session expired")
                return

            if parsed.path == "/admin/scenario":
                state.scenario_override = query.get("name", [None])[0]
                self._send_html(200, f"Scenario set to {html.escape(str(state.scenario_override))}")
                return

            if parsed.path != "/login":
                self.send_error(404, "Not Found")
                return

            length = int(self.headers.get("Content-Length", "0"))
            body = self.rfile.read(length).decode("utf-8", errors="replace")
            params = parse_qs(body)
            username = params.get("username", [""])[0]
            password = params.get("password", [""])[0]

            if username == state.valid_user and password == state.valid_pass:
                state.authenticated_until = time.time() + state.session_ttl
                self._send_html(
                    200,
                    "<html><body><h2>Login Successful</h2>"
                    "<p>You are signed in. Internet access granted.</p></body></html>",
                )
            else:
                self._send_html(
                    401,
                    "<html><body><h2>Authentication Failed</h2>"
                    "<p>Invalid username or password.</p></body></html>",
                )

        def _send_html(self, status: int, content: str):
            encoded = content.encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(encoded)))
            self.end_headers()
            self.wfile.write(encoded)

        def log_message(self, format, *args):
            # Suppress printing POST credentials; log only request line
            print(f"[MockPortal] {self.address_string()} - {format % args}")

    return MockPortalHandler


def main():
    parser = argparse.ArgumentParser(description="CampusConnect Mock Captive Portal Server")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8080)
    parser.add_argument("--username", default="student1")
    parser.add_argument("--password", default="campuspass")
    parser.add_argument("--ttl", type=int, default=300, help="Session lifetime in seconds")
    args = parser.parse_args()

    state = PortalState(args.username, args.password, args.ttl)
    server = ThreadingHTTPServer((args.host, args.port), make_handler(state))
    print(f"Mock Captive Portal listening on http://{args.host}:{args.port}/login")
    print(f"Probe endpoint: http://{args.host}:{args.port}/generate_204")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        server.shutdown()


if __name__ == "__main__":
    main()
