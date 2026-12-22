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

## Decision
- **API**: `PUT /v1/kyc/application/photos/{kind}` with the JPEG as the body, not multipart: one file, and nothing else to say
  about it. It can be repeated; a new photo replaces the old one. `ApplicationResponse.photos` says which ones the server has.
- **No route gives a photo back**: a stolen token can't fetch a document.
- **Limits**: 2 MB, and the body must begin like a JPEG. The server doesn't decode it: what is on the photo isn't checked,
  and decoding untrusted images is a risk without a use.
- **Deleted** with the answer, whichever it is, and with the account. A rejected person takes them again, as they type the numbers
  again. Photos of a document are also deleted when the draft gets a document of another type.

## Consequences
- An application can still be sent without photos: the app that is installed doesn't take them. They become required together
  with the camera in the app.
- Photos of a draft that is never sent stay until the account is deleted.
