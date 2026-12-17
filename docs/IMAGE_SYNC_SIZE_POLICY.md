# Image Sync Size Policy — HubSync

**Status:** approved product requirement; implementation not yet complete.  
**Date:** 2026-12-17  
**Branch:** `fix/sync-reconciliation-theme-2026-12-17`

## User outcome

Image sync should work smoothly by default without putting avoidable pressure on RAM, battery, storage, or the rest of HubSync. Users can explicitly opt into larger images when needed.

## Settings contract

Keep the existing **Sync images** master switch. Add a separate **Maximum image size** setting beneath it:

| Option | Meaning |
|---|---|
| 4 MiB | Light — conservative fallback |
| 5 MiB | Recommended default after chunked transfer is verified |
| 10 MiB | Larger images |
| 25 MiB | Large transfer mode; explicit opt-in |

The setting is per receiving/sending pair policy only if protocol negotiation is implemented. Until then it is a local maximum and must be enforced consistently by both endpoints; mismatched peers must fail visibly rather than silently truncate or discard data.

Do not expose higher-than-4-MiB options as working features until the chunk protocol is implemented. Existing sender and receiver both enforce the 4 MiB boundary today.

## Resource-safety requirements

1. Stream image data in bounded chunks and write to a durable temporary file; never read the complete image into RAM for transport or assembly.
2. Use a bounded worker/concurrency policy (initially one image transfer at a time) so image traffic cannot starve clipboard capture, text sync, or shelf interaction.
3. Persist transfer ID, expected length, chunk count, received-chunk bitmap/ledger, and checksum metadata so transfers can resume after network loss or process death.
4. Verify total length and SHA-256 before importing the final image into History.
5. Acknowledge only after the verified final image is durably stored.
6. Deduplicate chunks and completed transfers; handle out-of-order and repeated chunks safely.
7. Clean up stale incomplete transfers with a bounded retention policy; never delete the user's original source image.
8. Expose pending, transferring, paused, complete, too-large, and failed/retry states.
9. Larger mode must be explicit; no automatic compression or image-quality mutation by default.
10. Text and links must continue to sync even when an image exceeds the selected cap or image transfer is paused.

## Acceptance tests

- Exact boundaries: cap - 1 byte, cap, cap + 1 byte.
- All presets: 4, 5, 10, and 25 MiB.
- Sender and receiver with different configured caps.
- Interrupted transfer, app process death, resume, duplicate and out-of-order chunks.
- Invalid chunk index/count, incorrect declared size, checksum mismatch, truncated file, and stale partial cleanup.
- Low storage, weak/unstable network, relay payload constraints, and concurrent text capture.
- Measure peak RAM, CPU, battery/network activity, and responsiveness on supported phone/tablet devices.
- Verify text/links continue to work when images are disabled, paused, or rejected as too large.

## Initial implementation recommendation

Use a 5 MiB default only after the chunked path passes automated and physical-device tests. Keep larger modes opt-in and initially cap them at 25 MiB until measurements justify a higher limit. The setting controls the accepted file size, not the amount loaded into memory; bounded streaming is mandatory at every preset.

## Current verified source finding

The current implementation has a hard-coded 4 MiB image limit in `SyncManager`; the sender logs and skips an image over the limit. The receiver also rejects image payloads beyond its current bound. No end-to-end chunked/resumable implementation or user-facing per-image transfer status has been verified. This document does not claim those features are implemented.
