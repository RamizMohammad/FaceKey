# Face models (bundled in app/src/main/assets)

| File | What | Source | Licence | SHA-256 |
|---|---|---|---|---|
| `face_landmarker.task` | MediaPipe Face Landmarker (detector + 478-pt mesh + blendshapes), float16 | Google MediaPipe. Copy taken from GitHub mirrors (identical hash in two unrelated repos) because storage.googleapis.com is blocked from the dev sandbox. **Replace with the official file before release:** `curl -L -o app/src/main/assets/face_landmarker.task https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/latest/face_landmarker.task` | Apache-2.0 | `64184e22…0bc9ff` |
| `face_embedder.tflite` | MobileFaceNet, input `[2,112,112,3]` float32, `(x-127.5)/128`, output `[2,192]` | `syaringan357/Android-MobileFaceNet-MTCNN-FaceAntiSpoofing` (`MobileFaceNet.tflite`), converted from `sirius-ai/MobileFaceNet_TF` | MIT (repo, `docs/licenses/`); upstream weights Apache-2.0. **Check training-data terms (MS-Celeb-1M) before commercial release.** | `d8ba40c0…43b` |
| `anti_spoof_27.tflite` | MiniFASNetV2, crop 2.7x, input `[1,3,80,80]` BGR 0-255, output `[spoof, real, spoof]` | `minivision-ai/Silent-Face-Anti-Spoofing` (`resources/anti_spoof_models`), converted with litert-torch; softmax added | Apache-2.0 | `d2ae08a0…389939` |
| `anti_spoof_40.tflite` | MiniFASNetV1SE, crop 4x, same input and output | same | Apache-2.0 | `edb4f587…a22589` |

Notes
- `AntiSpoof` averages both models' "real" probability; a frame passes at 0.80 or more.
- They replaced the Deep Tree model (Dec 2026), which rejected over 98% of 754 real webcam frames in our test, against
  about 2% for the pair on straight-on frames. Only two public fake photos were available to test: both caught.
- Trained for print and replay (screen) attacks, not masks.
- Thresholds (`VerifyConfig.MIN_SIM_*`, `AntiSpoof.MIN_REAL`) are starting values:
  tune with the debug calibration log (`docs/RELEASE.md` §2).
- Changing `face_embedder.tflite` invalidates saved face scans (template stores the model hash).
