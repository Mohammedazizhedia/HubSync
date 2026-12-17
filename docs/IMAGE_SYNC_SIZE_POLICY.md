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


## Multi-image batch contract — clarified by user (2026-12-17)

A user may select a batch of several images at once (for example, 3–4 or 20). The app must accept the selection as **one batch job**, preflight every selected file, then schedule transfers **sequentially**. It must not launch one network transfer per image in parallel.

1. **Select once, queue once:** preserve the complete selected set and its order as one durable batch. Show the image count and total bytes before starting.
2. **Preflight the whole batch:** read each file's size and validate availability/type against the configured per-image cap and the absolute supported cap before sending any image.
3. **No silent partial batch:** if one or more selected images exceed the current per-image setting, pause before the first transfer and identify every over-limit image by filename/thumbnail and actual size. Offer a one-time larger allowance for this batch or a persistent settings change. Do not silently omit those images or send only the smaller ones.
4. **All-or-explicit decision:** the user can approve the larger size for the batch, change the configured cap, or cancel the batch. If any file exceeds the absolute supported maximum or is unavailable/corrupt, explain the exact blocker and hold the batch rather than pretending the whole selection was sent.
5. **Sequential worker:** process one image at a time (queue concurrency = 1 initially). Keep per-image progress and overall batch progress, e.g. “7 of 20”; preserve the queue across process death and network loss.
6. **Retry without duplication:** retry/resume the current failed image before advancing, unless the user explicitly chooses to skip/cancel that item. Any skip must be confirmed and shown in the final batch report.
7. **Keep the app responsive:** bounded disk-backed chunks, no whole-image RAM buffering, pausable image worker, and independent text/clipboard sync. Image transfer must not block capture, shelf gestures, or ordinary text sync.
8. **Completion report:** distinguish completed, pending/retry, and user-confirmed skipped items. “Batch complete” is shown only when every selected image has been received and verified, or the user explicitly confirms a partial result.

The size preference is **per image**, not a cumulative cap for the batch. A 20-image batch can therefore contain 20 files each within the selected limit; total batch bytes are displayed and transferred sequentially. A larger per-image exception must never silently change the persistent setting unless the user chooses “remember this limit”.

### Additional acceptance tests
- Queue 3–4 and 20 images; assert transfer concurrency never exceeds one and selection order is retained.
- Mix in-limit and over-limit files; assert no transfer starts until the user resolves the batch preflight.
- Approve a one-time batch exception; assert every valid selected image is delivered without changing the saved setting.
- Test absolute-cap and missing/corrupt-file blockers; ensure no false full-success status.
- Kill/restart the process mid-batch and interrupt the network; assert the current image resumes and remaining images stay queued.
- Fail one image; assert retry does not duplicate earlier completed images and the queue does not silently skip the failure.
- Confirm text sync and clipboard capture continue during a long image batch.


## Source-level implementation audit — 2026-12-17 (continued work)

The active branch source was inspected before changing the transport:

- `SyncManager.watch()` launches a new coroutine for each eligible image; there is no batch queue or concurrency gate at the image-job boundary.
- `sendImage()` currently reads each complete file with `File.readBytes()`, rejects anything above the hard-coded 4 MiB ceiling, and only writes a diagnostic log. This is not bounded-memory streaming and is not user-visible.
- `dispatch()` schedules durable outbox insertion in a separate coroutine and returns immediately. Relay publication is also asynchronous. Therefore, simply wrapping `sendImage()` in a mutex would serialize file reads/enqueue attempts but would **not** guarantee that image N is delivered before image N+1.
- The current receive path accepts one complete `img` envelope, saves it, and inserts it into History. There is no chunk manifest/assembly protocol, durable partial-chunk store, or per-transfer completion receipt.
- Source inspection did not establish an existing user-facing multi-image share/import workflow in the sync module. The batch UI entry point and the exact image-selection surface must be traced before wiring batch selection.

### Required implementation sequence (do not bypass)

1. Add a durable batch journal (batch ID, ordered item IDs, source URI/path ownership, per-image byte size/hash, selected cap, decision state, progress and retry state).
2. Add a preflight result model that identifies every over-limit/missing/unsupported file before any item is sent. An over-limit item pauses the entire batch; no partial send is allowed without explicit user confirmation.
3. Add a single-worker scheduler that advances only after recipient-confirmed durable receipt for the current image. Broker acceptance or outbox enqueue is not delivery.
4. Implement bounded chunk streaming and receiver-side disk assembly with validation, resumability, idempotency and final SHA-256 verification. Only then can a configurable cap above 4 MiB be enabled.
5. Add a visible batch review/progress/error/retry screen at the actual multi-image selection entry point.
6. Add automated tests and two-device LAN/Relay validation before closing the feature.

**No source implementation is claimed by this audit.** The current 4 MiB limit remains in force; larger files remain unsupported until the above protocol is implemented. The user's sequential multi-image batch requirement is accepted and remains open.


### Actual multi-image entry-point audit — 2026-12-17

The entry point is now identified; the earlier uncertainty is resolved:

- `AndroidManifest.xml` declares `ShareReceiverActivity` for both `ACTION_SEND` (`image/*`) and `ACTION_SEND_MULTIPLE` (`image/*`).
- `ShareReceiverActivity` reads the complete `EXTRA_STREAM` URI list (with `ClipData` fallback), but currently starts one raw background `Thread` per URI. Each thread calls `ImageStore.saveFromUri`; on completion the UI thread independently calls `HistoryRepository.addImage`.
- There is no whole-selection preflight, ordered durable batch record, user decision screen, or single worker at this entry point. The current “saved” toast can also represent only a subset if individual URI saves fail.
- Each `addImage` launches a separate repository coroutine. The SyncManager history watcher then launches a separate `sendImage` coroutine for each eligible image, so multi-share naturally fans out into concurrent sends.
- The repository already has a suspend `addImageAndAwait` persistence result, but the current share activity uses the fire-and-forget `addImage` wrapper. A batch implementation should use an explicit import path and must not trigger the ordinary watcher per image before batch preflight/approval.
- Important existing transport capability: the durable outbox already persists immutable encrypted envelopes; LAN has matching message ACK handling, and Relay has a separate authenticated recipient-receipt poller. However, `dispatch()` returns immediately and starts enabled LAN/Relay transports independently. A batch scheduler must be built around a well-defined per-peer/per-route completion policy; it cannot infer success from `dispatch()` returning, outbox enqueue, or Relay HTTP publish.
- Existing `ImageStore.saveFromUri` copies a single source URI to app-private storage with a bounded 64 KiB buffer and a 50 MiB import bound. This is an import/storage bound, not the current 4 MiB sync transport limit, and must not be confused with it.

**Next implementation slice:** refactor `ShareReceiverActivity` into a single batch intake: preserve URI order and grants, inspect every source's size/type/availability before starting network sends, save into app-private durable staging, present one all-or-explicit preflight decision, then hand the approved ordered paths to a durable sequential transfer worker. Do not start by changing the global history watcher or merely adding a mutex around `sendImage`.


### Recipient-completion semantics audit — 2026-12-17

The transport callbacks need one additional design gate before a batch scheduler can safely use them:

- LAN `sendLan` iterates all currently discovered peer addresses and launches one retry loop per peer. Its `onAcknowledged` callback is invoked for each matching ACK, but the current outbox record is transitioned to `DELIVERED` by the callback without tracking the complete intended peer set. A single peer ACK can therefore remove the shared outbox record while another peer has not acknowledged yet.
- Relay receipt handling validates the exact message ID and sender/recipient identity, then transitions the single outbox record to `DELIVERED` on the first matching recipient receipt. It does not aggregate receipts for all paired recipients.
- `dispatch` starts LAN and Relay independently when both are enabled. There is no durable per-message delivery target set or per-peer receipt ledger.

**Batch scheduler must not treat the current generic `DELIVERED` state as “all intended devices received this image.”** Before wiring sequential advancement, introduce an explicit delivery policy and durable recipient ledger: define the intended recipient set at batch start, record ACK/receipt per recipient, make duplicate receipts idempotent, and advance only when the selected policy is satisfied. If the intended policy is “at least one paired device”, label/report that honestly; if it is “all selected paired devices”, wait for every selected recipient and preserve pending recipients across restart. LAN and Relay acknowledgements must reconcile to the same recipient identity without double-counting. This is a prerequisite, not a cosmetic refinement.
