# FaceKey Privacy Policy (draft)

_Publisher: Loopax Technologies. Last updated: <date>._
_Draft for review. Have it checked before publishing._

## Summary
FaceKey is a passkey manager for Android. Your passkeys and face data stay on your phone.
FaceKey has no account, no server and no analytics.

## What FaceKey stores, and where
| Data | Where | Protection |
|---|---|---|
| Passkey private keys | Android Keystore (secure hardware) | Cannot be exported, not even by FaceKey |
| Passkey details (website, username, dates) | App-private storage on the phone | Excluded from backups |
| Face template (numbers computed from your face scan) | App-private storage on the phone | AES-256 encrypted with a Keystore key; no photos are ever saved |
| Settings (face unlock window, etc.) | App-private storage on the phone | Excluded from backups |

## Camera
The camera is used only while you are setting up or using face scan. Frames are processed
in memory on the phone and discarded. Screenshots of these screens are blocked.

## Network
FaceKey makes only these requests, and they contain no personal data:
- `https://<website>/.well-known/assetlinks.json`, to check that an app is allowed to use
  passkeys for that website.
- Google's public list of trusted browsers (`www.gstatic.com`).

## Sharing
FaceKey shares no data with anyone. Nothing is sold, uploaded or used for advertising.

## Your choices
- Delete your face data at any time: FaceKey settings → Delete face data.
- Delete individual passkeys: FaceKey settings → Manage passkeys.
- Uninstalling FaceKey deletes everything, including passkey keys.

## Biometric data and India's DPDP Act, 2023
Your face template is processed on the phone, with your explicit consent given before
setup, only to unlock your passkeys. You can withdraw consent by deleting your face data.

## Contact
<support email>
