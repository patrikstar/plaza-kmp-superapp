# ADR-039: Photos in the identity check

- **Status:** Accepted
- **Date:** 2026-12-22
- **Refines:** [ADR-037](ADR-037-identity-check-and-first-account.md) (the second step of what is checked)

## Context
The form is followed by photos: the front of the document, the back of an ID card, and a selfie. They are the most personal
data Plaza has, and they are needed only until the answer, which comes seconds after the application is sent.

### Where the server keeps them
1. **In PostgreSQL** — chosen. The answer and the deletion are one transaction, and deleting an account deletes the photos by
   itself. Nothing new to run. Large values make backups bigger, but these live briefly.
2. In object storage (S3, MinIO locally): right for many large files that stay. Another container, and a deletion that can
   fail after the database has already changed.

### How the app takes them
1. The phone's own camera app: little code and no permission, but no frame to aim with, and it may leave a copy in the gallery.
2. **A screen of our own on CameraX** — chosen. A frame for the document and the face, a look at the picture before it is sent, and
   nothing written to storage. It costs a dependency and the camera permission.

## Decision
- **API**: `PUT /v1/kyc/application/photos/{kind}` with the JPEG as the body, not multipart: one file, and nothing else to say
  about it. It can be repeated; a new photo replaces the old one. `ApplicationResponse.photos` says which ones the server has.
- **No route gives a photo back**: a stolen token can't fetch a document.
- **Limits**: 2 MB, and the body must begin like a JPEG. The server doesn't decode it: what is on the photo isn't checked,
  and decoding untrusted images is a risk without a use.
- **Deleted** with the answer, whichever it is, and with the account. A rejected person takes them again, as they type the numbers
  again. Photos of a document are also deleted when the draft gets a document of another type.

- **Required**: an application without them can't be sent (`photos.<kind>` in the field errors). A passport has no back.
- **App**: a step of the form after the document, because its type decides which photos are needed. Each photo is sent as soon as it is
  confirmed, after the draft, so that the server knows the type of document it belongs to.
- **The picture** is turned upright, reduced to 1600 pixels and encoded anew, which drops the metadata, such as the place. It is in
  memory only; after a rotation the camera opens again.
- **Platform code** is small: `rememberCameraAccess` and `CameraView` in `feature/kyc/ui`; the screen around them is shared.

## Consequences
- iOS got its camera later (Amendment 1).
- An app from before the camera can't send an application any more.
- Photos of a draft that is never sent stay until the account is deleted.

## Amendment 1 (2026-12-24): the camera on iOS
Both iOS apps use AVFoundation, the system's own framework: a session with one camera, a layer that shows it, and a photo output.
The picture is prepared as on Android: upright, at most 1600 pixels, encoded anew without the metadata, in memory only.
- **Written twice**: in Swift for the SwiftUI app, and in Kotlin for iOS-Compose, where it is the `actual` of `CameraView`. One Kotlin class for
  both would hide the most iOS-like code of the app behind an interface made for Compose.
- **The permission** is asked for once by the system; after a refusal the screen leads to the settings. The reason in the system's dialog is
  `NSCameraUsageDescription`, translated in each app's `InfoPlist.xcstrings`.
- **The simulator has no camera.** The SwiftUI app takes a drawn picture there, so the check can be finished; iOS-Compose says that there is no
  camera.

## Amendment 2 (2026-12-29): the camera is shared
`rememberCameraAccess` and the preview moved to `core:camera`, because Split scans QR codes (ADR-053). KYC keeps what is its own:
the frame, taking the photo and turning it upright.

The SwiftUI app does the same in Swift: `CameraAccess`, `CameraSession` and `CameraPreview` are in `Common/Camera`. In the simulator its scanner
has a paste button instead of the camera, so joining a group can be tried there.
