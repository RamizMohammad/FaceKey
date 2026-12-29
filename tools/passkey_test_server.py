#!/usr/bin/env python3
"""
FaceKey passkey test server: a tiny WebAuthn relying party that strictly verifies
what FaceKey returns, and prints a QR code to open it on the phone.

Setup (once):
    pip install webauthn qrcode

Run with the phone on USB (WebAuthn needs https or localhost, adb makes "localhost" work):
    adb reverse tcp:8765 tcp:8765
    python3 tools/passkey_test_server.py
    -> scan the QR (or open http://localhost:8765 in Chrome on the phone)

Or behind an HTTPS tunnel (e.g. `cloudflared tunnel --url http://localhost:8765`):
    python3 tools/passkey_test_server.py --url https://xxxx.trycloudflare.com

Register = create a passkey (pick FaceKey). Sign in = use it. Any encoding/signature bug in
FaceKey shows up as a red error with py_webauthn's exact reason.
"""
import argparse
import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

import qrcode
from webauthn import (
    generate_authentication_options,
    generate_registration_options,
    options_to_json,
    verify_authentication_response,
    verify_registration_response,
)
from webauthn.helpers import base64url_to_bytes, bytes_to_base64url
from webauthn.helpers.structs import (
    AuthenticatorSelectionCriteria,
    PublicKeyCredentialDescriptor,
    ResidentKeyRequirement,
    UserVerificationRequirement,
)

DB_FILE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "passkey_test_db.json")
STATE = {"reg": None, "auth": None}  # pending challenges (single-user test tool)


def load_db():
    if os.path.exists(DB_FILE):
        with open(DB_FILE) as f:
            return json.load(f)
    return {}


def save_db(db):
    with open(DB_FILE, "w") as f:
        json.dump(db, f, indent=2)


PAGE = """<!doctype html><html><head><meta name=viewport content="width=device-width,initial-scale=1">
<title>FaceKey test</title><style>
body{font-family:system-ui;margin:20px;max-width:600px} input,button{font-size:18px;padding:10px;margin:4px 0;width:100%}
pre{background:#111;color:#eee;padding:10px;white-space:pre-wrap;font-size:13px;border-radius:8px}
.ok{color:#2ecc71}.err{color:#ff6b6b}</style></head><body>
<h2>FaceKey passkey test</h2><p>RP ID: <b>__RPID__</b></p>
<input id=u placeholder="username" value="ramiz">
<button onclick=reg()>1. Register (create passkey)</button>
<button onclick=login()>2. Sign in (use passkey)</button>
<button onclick="reg().then(login)">Run both</button>
<pre id=log></pre>
<script>
const enc=b=>btoa(String.fromCharCode(...new Uint8Array(b))).replace(/\\+/g,'-').replace(/\\//g,'_').replace(/=+$/,'');
const dec=s=>Uint8Array.from(atob(s.replace(/-/g,'+').replace(/_/g,'/')+'==='.slice((s.length+3)%4)),c=>c.charCodeAt(0));
const log=(m,c='')=>{document.getElementById('log').innerHTML+=`<span class="${c}">${m}</span>\\n`};
const post=async(p,b)=>{const r=await fetch(p,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(b)});
  const j=await r.json(); if(!r.ok) throw new Error(j.error); return j;};
function credJSON(c){const r=c.response,o={id:c.id,rawId:enc(c.rawId),type:c.type,
  authenticatorAttachment:c.authenticatorAttachment,clientExtensionResults:c.getClientExtensionResults(),
  response:{clientDataJSON:enc(r.clientDataJSON)}};
  if(r.attestationObject){o.response.attestationObject=enc(r.attestationObject);o.response.transports=r.getTransports?r.getTransports():[];}
  else{o.response.authenticatorData=enc(r.authenticatorData);o.response.signature=enc(r.signature);
    o.response.userHandle=r.userHandle?enc(r.userHandle):null;}
  return o;}
async function reg(){try{log('— register: asking server for options');
  const o=await post('/register/options',{username:document.getElementById('u').value});
  o.challenge=dec(o.challenge);o.user.id=dec(o.user.id);(o.excludeCredentials||[]).forEach(c=>c.id=dec(c.id));
  log('— calling navigator.credentials.create() → pick FaceKey');
  const c=await navigator.credentials.create({publicKey:o});
  const v=await post('/register/verify',credJSON(c));log('✓ REGISTERED\\n'+JSON.stringify(v,null,2),'ok');
 }catch(e){log('✗ '+e.name+': '+e.message,'err');throw e;}}
async function login(){try{log('— sign in: asking server for options');
  const o=await post('/login/options',{});
  o.challenge=dec(o.challenge);(o.allowCredentials||[]).forEach(c=>c.id=dec(c.id));
  log('— calling navigator.credentials.get() → pick the FaceKey passkey');
  const c=await navigator.credentials.get({publicKey:o});
  const v=await post('/login/verify',credJSON(c));log('✓ SIGNED IN\\n'+JSON.stringify(v,null,2),'ok');
 }catch(e){log('✗ '+e.name+': '+e.message,'err');}}
</script></body></html>"""


class Handler(BaseHTTPRequestHandler):
    rp_id = "localhost"
    origin = "http://localhost:8765"

    def _send(self, code, body, ctype="application/json"):
        data = body.encode() if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def _json(self, code, obj):
        self._send(code, json.dumps(obj))

    def do_GET(self):
        if self.path == "/":
            self._send(200, PAGE.replace("__RPID__", self.rp_id), "text/html; charset=utf-8")
        else:
            self._send(404, "not found", "text/plain")

    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        body = json.loads(self.rfile.read(length) or b"{}")
        try:
            result = self.route(body)
            self._json(200, result)
        except Exception as e:  # show the exact verification error on the phone
            print(f"  ✗ {self.path}: {type(e).__name__}: {e}")
            self._json(400, {"error": f"{type(e).__name__}: {e}"})

    def route(self, body):
        db = load_db()
        if self.path == "/register/options":
            username = body.get("username") or "test"
            opts = generate_registration_options(
                rp_id=self.rp_id,
                rp_name="FaceKey Test",
                user_name=username,
                user_display_name=username.title(),
                authenticator_selection=AuthenticatorSelectionCriteria(
                    resident_key=ResidentKeyRequirement.REQUIRED,
                    user_verification=UserVerificationRequirement.REQUIRED,
                ),
                exclude_credentials=[
                    PublicKeyCredentialDescriptor(id=base64url_to_bytes(cid))
                    for cid, c in db.items() if c["username"] == username
                ],
            )
            STATE["reg"] = (opts.challenge, username)
            print(f"→ register options for {username!r}")
            return json.loads(options_to_json(opts))

        if self.path == "/register/verify":
            challenge, username = STATE["reg"] or (None, None)
            if challenge is None:
                raise ValueError("no pending registration")
            v = verify_registration_response(
                credential=body,
                expected_challenge=challenge,
                expected_rp_id=self.rp_id,
                expected_origin=self.origin,
                require_user_verification=True,
            )
            cid = bytes_to_base64url(v.credential_id)
            db[cid] = {
                "username": username,
                "public_key": bytes_to_base64url(v.credential_public_key),
                "sign_count": v.sign_count,
            }
            save_db(db)
            STATE["reg"] = None
            print(f"  ✓ registered {username!r} credential {cid[:16]}…")
            return {
                "credential_id": cid,
                "aaguid": v.aaguid,
                "fmt": str(v.fmt),
                "user_verified": v.user_verified,
                "device_type": str(v.credential_device_type),
                "backed_up": v.credential_backed_up,
                "sign_count": v.sign_count,
            }

        if self.path == "/login/options":
            # Empty allowCredentials = discoverable passkeys (FaceKey lists all for this rpId).
            opts = generate_authentication_options(
                rp_id=self.rp_id, user_verification=UserVerificationRequirement.REQUIRED
            )
            STATE["auth"] = opts.challenge
            print("→ login options")
            return json.loads(options_to_json(opts))

        if self.path == "/login/verify":
            if STATE["auth"] is None:
                raise ValueError("no pending sign-in")
            cred = db.get(body.get("id"))
            if cred is None:
                raise ValueError("unknown credential id (register first, or the DB was reset)")
            v = verify_authentication_response(
                credential=body,
                expected_challenge=STATE["auth"],
                expected_rp_id=self.rp_id,
                expected_origin=self.origin,
                credential_public_key=base64url_to_bytes(cred["public_key"]),
                credential_current_sign_count=cred["sign_count"],
                require_user_verification=True,
            )
            user_handle = (body.get("response") or {}).get("userHandle")
            cred["sign_count"] = v.new_sign_count
            save_db(db)
            STATE["auth"] = None
            print(f"  ✓ signed in as {cred['username']!r}")
            return {
                "username": cred["username"],
                "user_verified": v.user_verified,
                "new_sign_count": v.new_sign_count,
                "user_handle_returned": bool(user_handle),
                "device_type": str(v.credential_device_type),
                "backed_up": v.credential_backed_up,
            }

        raise ValueError(f"unknown path {self.path}")

    def log_message(self, *args):  # keep the console readable
        pass


def main():
    ap = argparse.ArgumentParser(description="FaceKey passkey test server")
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--url", help="public HTTPS URL if using a tunnel (default http://localhost:PORT)")
    ap.add_argument("--reset", action="store_true", help="forget all registered test passkeys")
    args = ap.parse_args()

    url = (args.url or f"http://localhost:{args.port}").rstrip("/")
    Handler.origin = url
    Handler.rp_id = urlparse(url).hostname
    if args.reset and os.path.exists(DB_FILE):
        os.remove(DB_FILE)

    qr = qrcode.QRCode(border=1)
    qr.add_data(url)
    qr.print_ascii(invert=True)
    print(f"\nOpen on the phone: {url}   (rpId: {Handler.rp_id})")
    if not args.url:
        print(f"USB phone? run first:  adb reverse tcp:{args.port} tcp:{args.port}")
    print("Ctrl+C to stop.\n")

    ThreadingHTTPServer(("127.0.0.1", args.port), Handler).serve_forever()


if __name__ == "__main__":
    main()
