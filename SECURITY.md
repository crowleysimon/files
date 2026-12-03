# Security policy

## Supported versions

Fixes are applied to the `main` branch. There are no maintained release branches.

## Reporting a vulnerability

Please report security issues privately through GitHub's
[security advisories](../../security/advisories/new) for this repository rather than
opening a public issue. Include the app version, device and Android version, and steps
to reproduce.

## Scope

Files is local-first with no accounts, no analytics, no crash SDKs, and no `INTERNET`
permission (`android:usesCleartextTraffic="false"`). `app/src/main/AndroidManifest.xml`
declares `MANAGE_EXTERNAL_STORAGE` (plus `<queries>` for
`MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`). `android:allowBackup="true"` is configured
with `backup_rules.xml` and `data_extraction_rules.xml` excluding `files.db`,
`files.db-wal`, and `files.db-shm` from cloud backup and device transfer while allowing
app preferences to restore.

Areas worth scrutinising include:

- **Read-only document provider (`FilesDocumentsProvider`, `DocumentIds`)**: exported
  provider gated by `android.permission.MANAGE_DOCUMENTS`; must resist path traversal or
  path confusion, enforce canonical path containment inside configured storage roots,
  check `Environment.isExternalStorageManager()`, and reject write modes.
- **File operations (`FileOperations`, `NameRules`, `DestinationRules`)**: copy, move,
  rename, and delete operations must never overwrite conflicting targets or escape the
  intended destination.
- **`FileProvider` & picker intents (`MainActivity`, `PickerDelivery`)**:
  `androidx.core.content.FileProvider` (`exported="false"`, `grantUriPermissions="true"`)
  and `OPEN_DOCUMENT` / `GET_CONTENT` intent handling must not grant wider URI access
  than the selected file(s).
