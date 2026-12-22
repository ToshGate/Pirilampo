"""Stands in for Cloudflare Access in front of the test Firefly III.

8081: like Access with "Return 401 Response" (401 + HTML when the service token is missing or wrong).
8082: like Access without it (302 to a login page on 8083).
Accepts CF-Access-Client-Id/Secret = pirilampo.access / segredo-teste, or X-Pirilampo-Key: chave-teste.
Forwards everything else, Authorization included, to Firefly on 8080, and logs what it saw (no secrets).
"""
import http.client, http.server, socketserver, threading, sys

UPSTREAM = ("localhost", 8080)
LOGIN = "http://localhost:8083/cdn-cgi/access/login"

def allowed(h):
    return (h.get("CF-Access-Client-Id") == "pirilampo.access" and h.get("CF-Access-Client-Secret") == "segredo-teste") \
        or h.get("X-Pirilampo-Key") == "chave-teste"

def handler(mode):
    class H(http.server.BaseHTTPRequestHandler):
        def log_message(self, *a): pass
        def _go(self):
            ok = allowed(self.headers)
            print(f"[{mode}] {self.command} {self.path.split('?')[0]} cf={'CF-Access-Client-Id' in self.headers} "
                  f"bearer={str(self.headers.get('Authorization','')).startswith('Bearer ')} -> {'pass' if ok else 'block'}", flush=True)
            if not ok:
                if mode == "redirect":
                    self.send_response(302); self.send_header("Location", LOGIN); self.send_header("Content-Length", "0"); self.end_headers()
                else:
                    body = b"<html><body>Unauthorized</body></html>"
                    self.send_response(401); self.send_header("Content-Type", "text/html"); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
                return
            n = int(self.headers.get("Content-Length") or 0)
            data = self.rfile.read(n) if n else None
            headers = {k: v for k, v in self.headers.items() if k.lower() not in ("host", "cf-access-client-id", "cf-access-client-secret", "x-pirilampo-key", "connection")}
            c = http.client.HTTPConnection(*UPSTREAM, timeout=60)
            c.request(self.command, self.path, body=data, headers=headers)
            r = c.getresponse(); out = r.read()
            self.send_response(r.status)
            for k, v in r.getheaders():
                if k.lower() not in ("transfer-encoding", "connection", "content-length"): self.send_header(k, v)
            self.send_header("Content-Length", str(len(out))); self.end_headers(); self.wfile.write(out)
        do_GET = do_POST = do_PUT = do_DELETE = _go
    return H

class LoginPage(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        body = b"<html><body>Cloudflare Access login</body></html>"
        self.send_response(200); self.send_header("Content-Type", "text/html"); self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)

class T(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True; allow_reuse_address = True
servers = [T(("127.0.0.1", 8081), handler("401")), T(("127.0.0.1", 8082), handler("redirect")), T(("127.0.0.1", 8083), LoginPage)]
for s in servers: threading.Thread(target=s.serve_forever, daemon=True).start()
print("fake access up", flush=True)
threading.Event().wait()
