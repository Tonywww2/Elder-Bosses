"""Loopback-only preview server; captures can only write two known local PNGs."""
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from pathlib import Path
import argparse

ROOT = Path(__file__).resolve().parents[1] / 'preview'

class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(ROOT), **kwargs)

    def do_POST(self):
        if self.path not in ('/capture/model-sheet.png', '/capture/motion-sheet.png'):
            self.send_error(404); return
        length = int(self.headers.get('Content-Length', '0'))
        if not 0 < length <= 8 * 1024 * 1024:
            self.send_error(413); return
        image = self.rfile.read(length)
        if not image.startswith(b'\x89PNG\r\n\x1a\n'):
            self.send_error(400); return
        (ROOT / self.path.rsplit('/', 1)[-1]).write_bytes(image)
        self.send_response(200); self.end_headers(); self.wfile.write(b'saved')

if __name__ == '__main__':
    parser = argparse.ArgumentParser(); parser.add_argument('--port', type=int, default=8767)
    args = parser.parse_args()
    print(f'Preview: http://127.0.0.1:{args.port}', flush=True)
    ThreadingHTTPServer(('127.0.0.1', args.port), Handler).serve_forever()
