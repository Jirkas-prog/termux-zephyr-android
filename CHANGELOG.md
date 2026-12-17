# Changelog

## 1.0.3

- Add complete Czech and English Android interface resources, including setup,
  accessibility labels, help, download progress and updater errors.
- Offer language selection on first launch and from the main screen. Preserve
  the choice across restarts and upgrades without translating terminal output.
- Store transient UI notices by resource name so they follow language changes.
- Add adaptive and themed launcher icons while preserving the original Z mark
  and the Android 7 legacy icon.
- Add language, migration and layout tests; provide English and Czech guides.
- Prepare releases as drafts for verification before publication.

## 1.0.2

- Validate installation independently of unfinished student exercises.
- Preserve local commits, verify origins and reject manager downgrades.
- Keep exercise selection across rotation, accept slow Termux callbacks and
  preserve operation errors during status polling.
- Resume pending APK installation without duplicate downloads or permission loops.
- Remove incomplete backup archives and write installation state atomically.
