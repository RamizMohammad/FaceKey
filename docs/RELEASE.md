# FaceKey release checklist

## 1. Models and licences (blocking)
- [ ] `face_landmarker.task`: Apache-2.0 (Google). OK.
- [ ] `face_embedder.tflite`: confirm the weights allow **commercial** use (many InsightFace
      weights are non-commercial). Record source + licence here.
- [ ] `anti_spoof_27.tflite`, `anti_spoof_40.tflite`: confirm licence (Silent-Face repo is Apache-2.0; check the weights).
- [ ] Photo and screen attacks tested on a real phone (print, another phone, laptop), logged as "photo" / "screen".
- [ ] Release builds refuse face unlock without both `anti_spoof_*.tflite` files (by design).

## 2. Threshold tuning (blocking)
Use a **debug** build:
1. Settings → Face unlock → Label = `me` → do ~20 passkey sign-ins in varied light.
2. Label `other-person` → 3–5 different people try your phone.
3. Labels `photo` and `screen` → hold up your photo (print) and a video on another phone.
4. Settings → Share log → send the CSV.
Then set in `VerifyConfig`:
- `MIN_REAL_SCORE` above every photo/screen `real` score, ideally with margin.
- `MIN_SIM_*` above every other-person similarity, while keeping your own pass rate ≥ 95%.
- If those two can't both be met, the embedding/anti-spoof model is too weak for release.

## 3. Build and signing
- [ ] Create an upload key: `keytool -genkeypair -v -keystore facekey-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`
- [ ] `keystore.properties` in project root (git-ignored):
      `storeFile=facekey-upload.jks`, `storePassword=…`, `keyAlias=upload`, `keyPassword=…`
- [ ] Enroll in Play App Signing.
- [ ] Build `bundleRelease`, install via internal testing, and **re-run all phase checklists on the
      minified release build** (R8 issues only show here).
- [ ] Bump `versionCode` / `versionName`.

## 4. Play Console
- **Permissions**
  - CAMERA: "Used only for on-device face verification to unlock passkeys."
  - INTERNET: "Verifies app ↔ website links (Digital Asset Links); no user data is sent."
- **Data safety form** (verify current wording in Play Console):
  - Data collected: none sent off device. Face data is processed on device only, not collected.
  - Data shared: none. Encryption: yes (on-device). Deletion: users can delete in-app.
- **Privacy policy URL**: host `docs/PRIVACY.md` (e.g. on mohammadramiz.in).
- **Listing**: say clearly that face unlock is less secure than fingerprint and only works
  for a limited time after fingerprint/PIN.
- Target the current required API level at submission time.

## 5. Known limitations (document or fix)
- Passkeys are device-bound: no sync/backup. Losing the phone means relying on each site's recovery.
- Public-suffix check is a partial list (`DomainRules`).
- `assetlinks.json` `include` statements are not followed.
- No hybrid (QR / cross-device) support.
- Root detection / Play Integrity not implemented.
