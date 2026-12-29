# FaceKey — Plan

An Android **passkey provider service** (no app-drawer app) that unlocks passkeys with a
multi-angle face scan, so oily or wet fingers don't block sign-in.

- Package: `com.loopax.facekey`
- Min Android: 14 (API 34) — needed for third-party Credential Manager providers
- Workflow: Claude writes the code; Ramiz builds, installs, tests and reports results.

## Security model (decided)

| Rule | Why |
|---|---|
| Passkey private keys live in Android Keystore (StrongBox when available), non-exportable | Keys never leave secure hardware |
| Keys are **not** bound to system user-auth; FaceKey gates use itself | Lets our own face check unlock them |
| **Trust window** (Apple Duo model): face unlock only works for N minutes (default 45) after a strong auth (fingerprint/PIN) | A stolen phone or a photo still has to beat the PIN first |
| Reboot, lockout, or window expiry → strong auth required again | Limits the attack window |
| Only face *embeddings* are stored, encrypted; never images; all on-device | Privacy / DPDP Act |
| Attestation `none`, device-bound passkeys (no sync) for v1 | Simpler; sync is a later decision |

## Phases

### Phase 1 — Passkey provider core (system auth) ✅ code written
Goal: FaceKey shows up as a passkey provider and can register/sign in on real sites,
using fingerprint/PIN for now.
- Gradle project, service-only manifest (no launcher activity)
- `CredentialProviderService` for create + get
- WebAuthn: authenticatorData, COSE key, `none` attestation, ES256 assertions
- Caller origin: privileged browsers (Chrome) via allowlist, apps via `android:apk-key-hash`
- Keystore key management + passkey metadata store
- `AuthGate` interface with `SystemAuthGate` (BiometricPrompt, strong biometric or PIN)
- Minimal settings screen (reached from system Settings) to list/delete passkeys

**Test checklist (Ramiz):**
1. Open project in Android Studio, let it sync, run on an Android 14+ phone.
2. Settings → Passwords, passkeys & accounts → enable **FaceKey** (set as preferred/additional provider).
3. In Chrome open https://webauthn.io → enter a username → **Register**. FaceKey should appear; confirm with fingerprint/PIN.
4. Click **Authenticate** → pick the FaceKey passkey → should succeed.
5. Repeat on https://passkeys.io or a real site (e.g. GitHub) if you like.
6. Open FaceKey settings (gear next to FaceKey in that Settings screen) → passkey listed → delete works.
7. Report: anything that fails + logcat filtered by tag `FaceKey`.

If FaceKey doesn't appear inside Chrome: check Chrome → Settings → Autofill services and
allow another service; and make sure FaceKey is enabled in system settings.

### Phase 2 — Trust window & lockout policy ✅ code written
- `SecurityPolicy`: last strong-auth time on the monotonic clock + boot count (reboot or
  clock change ends the window), configurable window (15/30/45/60/120, default 45 min),
  3 face failures in a row → lockout, "Lock now"
- A face success does **not** extend the window; only fingerprint/PIN starts a new one
- `PolicyAuthGate`: no face → system auth; window expired → system auth with a reason;
  inside window → face scan (retries until lockout) → falls back to system auth
- `FaceVerifier` interface (Phase 4 plugs in the real camera verifier)
- Debug-only `SimulatedFaceVerifier` (dialog: match / no match / use PIN) to test now
- Settings: status line, window picker, Lock now, developer toggle (debug builds only)

**Test checklist (Ramiz, debug build):**
1. FaceKey settings → tick **Developer: simulate face scan** → status says "Locked".
2. webauthn.io → Authenticate → you get fingerprint/PIN (with "needs a fingerprint or PIN
   check first") → succeed → settings now shows "Active … ~45 min".
3. Authenticate again → simulated face dialog → **Face matches** → signs in, no PIN.
4. Authenticate → **No match** twice (dialog reappears) → third **No match** → PIN prompt
   says "Too many face attempts" → settings shows "Locked".
5. Set window to 15 min, wait it out (or **Lock now**) → next use asks for PIN again.
6. Reboot the phone → next use asks for PIN again.
7. **Use PIN** in the dialog → PIN prompt, success restarts the window.

### Phase 3 — 8-angle face enrollment ✅ code written
Slots = **straight + 8 directions** around a ring (Face ID-style: move your head in a
circle, segments fill in whichever direction you turn, no "turn left" sign confusion).
- `FaceTracker`: MediaPipe Face Landmarker (VIDEO mode, 2 faces max to reject extras,
  blendshapes for eye-blink, transform matrix for yaw/pitch/roll)
- `FaceGeometry`: mirrored screen-space nose offset (direction), 5-point ArcFace alignment
- `FaceQuality`: brightness + Laplacian sharpness on the aligned crop
- `FaceEmbedder`: TFLite float32 model, shape read at runtime, L2-normalised output
- `EnrollmentSession`: straight first (sets baseline), then ring; 3 stable samples per
  slot; same-person check vs straight mean
- `FaceTemplateStore`: template (all samples per slot + model hash) AES-256-GCM encrypted
  with a Keystore key; delete removes file + key
- `EnrollActivity`: consent → fingerprint/PIN (also starts trust window) → camera
  permission → guided scan with ring UI; debug builds show live numbers
- Settings: set up / redo / delete face data
- Tunables in `EnrollConfig` (thresholds are first guesses)

**Before testing:** add the two model files, see `models/README.md`.

**Test checklist (Ramiz):**
1. Settings → **Set up face scan** → consent → fingerprint/PIN → allow camera.
2. Look straight: circle turns green. Then slowly move your head in a circle: all 8
   segments should fill. Note which ones are hard to fill.
3. Check hints: cover light ("More light"), move far ("Move closer"), close eyes,
   tilt head, bring a second person in ("Only one face").
4. Mid-scan, swap to another person → should say "Keep the same face in view".
5. Finish → "Face scan saved" → settings shows the date. Delete face data works.
6. Send me: the yellow debug numbers for a straight face and at each direction
   (screenshot is fine), how long the scan took, and any crash logcat (`FaceKey`).

### Phase 4 — Face verification + liveness ✅ code written
- Challenge: **look straight → 2 random directions** (≥ 90° apart), each held steady
  for 3 frames; 12 s total
- Each step: quality gates + passive anti-spoof (`anti_spoof.tflite`, real ≥ 0.80) +
  embedding vs that pose's enrolled samples (best cosine; straight ≥ 0.55, turned ≥ 0.45,
  average ≥ 0.50)
- Fails immediately on: spoof score low, face mismatch, face lost > 0.7 s mid-challenge,
  second face mid-challenge, timeout → counts toward the 3-failure lockout
- `FaceVerifyDialog`: full-screen camera over the passkey request, ring shows the target
  direction, "Use PIN" and "Cancel" buttons, reason of last failure shown on retry
- `CameraFaceVerifier` now the default verifier when: face enrolled, models present,
  camera permission granted, and (release) anti-spoof model present
- Template from a different embedder model → falls back to PIN (redo scan)
- Debug overlay + logcat (`FaceKey`, debug level) show sim / real scores per step

**Before testing:** add `anti_spoof.tflite` too (see `models/README.md`), turn **off**
"Developer: simulate face scan", and enroll (Phase 3).

**Test checklist (Ramiz):**
1. webauthn.io → Authenticate → first time: fingerprint/PIN (starts window).
2. Authenticate again → camera opens → look straight, then follow the 2 directions →
   signs in without PIN. Try with oily/wet fingers, the actual use case.
3. Someone else's face → "face didn't match" → after 3 fails → PIN with "Too many face attempts".
4. Your photo on another phone / printed → should fail with "liveness check failed".
   **Most important result**; send the `real` scores you see.
5. Walk out of frame mid-challenge → "face left the frame".
6. "Use PIN" button → PIN prompt; Cancel → request cancelled.
7. Send: sim + real numbers for you (several tries, different lighting), for another
   person, and for a photo/screen. I'll tune `VerifyConfig` from these.

### Phase 5 — Management & UX ✅ code written
- Material 3 theme; settings rebuilt as cards: **Status** (provider on/off detected via
  `CredentialManager.isEnabledCredentialProviderService`, face-unlock state), **Face scan**
  (set up / redo / delete), **Face unlock** (window, lock now, debug simulate),
  **Passkeys** (count → manager), **App** (app-drawer toggle, privacy note, version)
- `PasskeysActivity`: searchable list (site / username), sorted by last use, tap for
  details (created, last used) and delete with a clear warning
- Passkeys record **last used**; the system picker orders entries by it
- `OnboardingActivity` (shown once): turn on provider → optional face scan → try webauthn.io;
  live ✓ status as each step completes
- **Launcher decision:** Android 10+ shows an app-drawer entry anyway (we request camera),
  which would open App Info. So FaceKey ships an `activity-alias` launcher entry that opens
  settings, and a switch to hide it. Still no app UI apart from settings.

**Test checklist (Ramiz):**
1. Fresh install → open FaceKey from the app drawer → onboarding appears once.
2. Step 1 button → system screen → turn on FaceKey → back → shows ✓.
3. Step 2 → face scan → back → ✓. Step 3 opens webauthn.io.
4. Settings: Status card says "FaceKey is on" (or the fallback line if the check is
   unsupported on your phone; tell me which).
5. Create passkeys on 2–3 sites → Manage passkeys → search works, ordering follows last
   use, details show dates, delete removes it (and it stops appearing in the picker).
6. Turn off "Show FaceKey in app drawer" → icon disappears (or becomes an App info entry;
   tell me which on your launcher) → settings still reachable from system passkey settings.
7. Dark mode looks right.

### Phase 6 — Hardening & release ✅ code written
**Caller security**
- `AssetLinks`: native apps may only use passkeys for an rpId whose
  `https://<rpId>/.well-known/assetlinks.json` lists the app's package + cert fingerprint
  (`get_login_creds` or `handle_all_urls`). Cached (allow 24 h, deny 1 h); checked in the
  background before any key is created/used; fast cached check when listing.
- `BrowserAllowlist`: Google's published privileged-browser list, refreshed daily, validated,
  bundled Chrome-only file as fallback.
- `DomainRules`: rejects bare TLDs, common public suffixes (co.in, github.io…), IPs.

**Device hardening**
- `FLAG_SECURE` on enrollment and verification screens (no screenshots/recording).
- No screen lock → face unlock off and trust window cleared.
- Release build that is debuggable at runtime → face unlock off (tamper signal).
- Backups and device transfer exclude all app data.

**Tuning tools (debug only)**: per-step scores logged to a CSV with a label
(me / other-person / photo / screen / mask); Settings → Share log.

**Release**: R8 minify + resource shrink, ProGuard rules for MediaPipe/TFLite/Credentials,
signing from git-ignored `keystore.properties`, `docs/PRIVACY.md` (draft),
`docs/RELEASE.md` (licences, tuning procedure, Play data-safety notes, limitations).

**Test checklist (Ramiz):**
1. Chrome on webauthn.io still works (allowlist path). After the first launch, check
   logcat for "Browser allowlist refreshed".
2. Try another browser (Edge/Brave/Firefox) after the refresh: should now get web origins.
3. A native app with passkeys (e.g. a Google-sample app or any app with assetlinks):
   works when linked; an unlinked test app gets "App not linked to …".
4. Screenshot during face scan → blocked/black.
5. Remove the screen lock → face unlock off; set it again → fingerprint/PIN restarts the window.
6. Calibration: follow `docs/RELEASE.md` §2 and send me the CSV.
7. `assembleRelease` with models present → install → repeat Phase 1 + 4 checklists
   (R8 problems only appear in release).

### Later (optional)
- Encrypted passkey backup/sync, CTAP hybrid (QR) support, Wear OS

## UI port (Stitch "Face ID-inspired" design) ✅ code written
Source: `stitch_facekey_biometric_ui_prompts/` export (24 screens). Prompts in `docs/STITCH_PROMPTS.md`.
- Tokens: `values/colors.xml` + `values-night/colors.xml` (Stitch light/dark palette), `type.xml`
  (Inter type scale), `dimens.xml`; Inter 4.1 bundled in `res/font` (OFL, `docs/licenses/`).
- `TickRingView`: 72 ticks / 8 arcs (arc k centred on k·45°, same as enrollment slots), idle /
  filled (120 ms fade) / active white / all-green / all-red / locked / faint, green glow outline,
  outward arrow for the verification target. `CircleCameraView`: circular PreviewView + icon swap.
- Scan (black): `EnrollActivity` states consent → scan (8-segment progress, "N of 8 angles") →
  saved, plus errors (camera access, models missing, no screen lock). `FaceVerifyDialog`: site pill,
  retry banner, "Turn your head up-right · Step 2 of 3", Use PIN / Cancel, then Signed in /
  Face not recognized (shake, Try again / Use PIN) / Too many face attempts.
- Settings (inset grouped): Status, Face scan, Face unlock (bottom-sheet window picker), Passkeys,
  App, Developer (debug). Passkeys list with search + relative "Last used", detail bottom sheet.
  Onboarding with step rows and ✓ states.
- Behaviour change: every failed face check now counts toward lockout even if the user cancels
  from the failure screen (`FaceResult.NoMatch.next`).

**Test checklist (Ramiz):** light + dark on every settings screen; enroll end-to-end (ring fills
per direction, segments count up); verify success / fail / lock screens; deny camera permission;
remove screen lock → error state; screenshot blocked on scan screens.

## UI redesign (cobalt / true black, Dec 2026) ✅ code written
Design: the "FaceKey app redesign" canvas in Claude (26 screens). Replaces the Stitch UI above.
- Colours: `values/colors.xml` and `values-night/colors.xml`. Cobalt `#1B45D6`; true black in dark theme;
  green only for success, red for failure, amber for fixable problems. Headings use Inter Tight (OFL, `docs/licenses/`).
- New screens: `HomeActivity` (launcher), `PasskeyDetailActivity`, `UnlockWindowActivity`.
  Android's own settings still open `SettingsActivity`.
- `TickDialView` = still 72-tick ring, `TickRingView` = animated scan ring.
- `ScanLook`: the live camera screen is white in both themes (it lights the face); results follow the theme.
- Home can start the face unlock window with fingerprint/PIN (`SystemAuthGate`, then `recordStrongAuth`).

**Test checklist (Ramiz):** Home in its three states (not set up / minutes left / paused); Lock now; every
screen in light and dark; setup end to end; sign-in match, one failure, three failures; deny camera;
no passkeys; delete a passkey; open FaceKey from Android's passkey settings; a short phone if you have one.

### Settings page + theme choice ✅ code written
- `activity_settings.xml`: status card (is Android using FaceKey?), then Face unlock, Theme and App groups.
- `ThemeChoice` (System / Light / Dark) is saved in app-private prefs, applied in `FaceKeyApp` at start.

**Test:** each theme choice while the phone is in light and in dark; close and reopen the app; a sign-in
with FaceKey set to the opposite theme of the phone; status card with FaceKey turned off.

## Detection reliability, round 1 (logic only) ✅ code written
Same models and same match/liveness thresholds as before.
- Distance is measured in 3D: turning the head no longer reads as "too far".
- Sweep works at any frame rate: smoothing and speed use time, and ticks passed between two frames are lit.
- "Straight" allows a phone held low (up/down ±25°); one bad straight sample can't block setup any more.
- Looking down no longer blocks samples (eyes-open is checked on the straight step only).
- Light is read on bare skin (forehead, nose, cheeks), steadied over 350 ms, and uses the camera's real exposure
  (`ExposureMeter`). New: light behind you, half the face in shadow, blown-out skin. Colour needs the scene to agree.
- Sign-in: the clock stops while light/distance is wrong; an interrupted scan starts over from zero; a scan that saw
  nothing suspicious ends as `FaceResult.Unclear` (not counted). Any spoof flag or weak match still counts.
- Liveness decides on at least 5 judged frames (was 2).

**Next:** measure and, if better, replace the recognition and liveness models; then set thresholds from real numbers.

## Detection reliability, round 2 ✅ code written
- Phone angle (`PhoneAngle.kt`): before the sweep the face angle tells whether the phone is too low, too high, off to
  the side or tilted, and the screen says which way to move it. During the sweep the gravity sensor (`GravityMeter`)
  catches a phone that turns by more than 20° and asks to keep it still.
- Liveness runs on straight-on frames only: 3 before the sweep and 3 after it ("Now look straight again").
  Same threshold, same allowed share of flags, still at least 5 judged frames. Matching still uses every sample.
- Calibration log has yaw, pitch, roll, size and light per sample (new file, `calibration2.csv`).

## Detection reliability, round 3: new liveness model ✅ code written
Phone log (Dec 30, 6 scans of the owner): matching scored 0.50–0.98 against an average limit of 0.45, so it is fine and unchanged.
The Deep Tree liveness model flipped between "real" and "fake" on the same face and caused the failures.
- `AntiSpoof` now uses two MiniFASNet models (see `models/README.md`); a frame needs 0.80. Rule per scan is unchanged:
  at least 5 judged frames, at most 34% flagged.
- 0.5 s for the camera to settle before the first sample; a hint when the head turns more than 38°.
- An interrupted scan no longer says "That didn't look like you".
- **Must test before trusting it:** printed photo, photo on another phone, video on another phone, laptop screen.
