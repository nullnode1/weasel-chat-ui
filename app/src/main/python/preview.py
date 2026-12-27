"""Serve one project snapshot via a short-lived, loopback-only URL."""
import json, secrets, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import unquote, urlsplit
from pathlib import PurePosixPath

current = None
types = {'html':'text/html','js':'text/javascript','mjs':'text/javascript','css':'text/css','svg':'image/svg+xml','json':'application/json','txt':'text/plain'}

def stop():
    global current
    if current:
        current.shutdown()
        current.server_close()
        current = None

def start(raw, entry):
    global current
    files = json.loads(raw)
    assert entry in files and entry.endswith('.html')
    stop()
    prefix = '/' + secrets.token_hex(18) + '/'
    class Handler(BaseHTTPRequestHandler):
        def setup(self):
            self.request.settimeout(5)
            super().setup()
        def log_message(self,*args):
            pass
        def do_GET(self):
            path = unquote(urlsplit(self.path).path)
            name = path[len(prefix):]
            mime = types.get(PurePosixPath(name).suffix[1:])
            if self.headers.get('Host') != self.server.host or not path.startswith(prefix) or not mime or name not in files:
                self.send_error(404)
                return
            data = files[name].encode()
            self.send_response(200)
            self.send_header('Content-Type',mime+'; charset=utf-8')
            self.send_header('Content-Length',str(len(data)))
            self.send_header('Cache-Control','no-store')
            self.send_header('Referrer-Policy','no-referrer')
            self.send_header('X-Content-Type-Options','nosniff')
            self.send_header('Content-Security-Policy',"default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'; worker-src 'none'")
            self.end_headers()
            self.wfile.write(data)
    server = ThreadingHTTPServer(('127.0.0.1',0),Handler)
    current = server
    server.host = '127.0.0.1:%s'%server.server_port
    threading.Thread(target=server.serve_forever,daemon=True).start()
    def expire():
        time.sleep(900)
        if current is server:
            server.shutdown()
            server.server_close()
    threading.Thread(target=expire,daemon=True).start()
    from urllib.parse import quote
    return 'http://'+server.host+prefix+quote(entry)
