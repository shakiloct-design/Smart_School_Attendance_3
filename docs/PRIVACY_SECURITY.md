# Privacy & Security Design

Smart School Attendance handles minors' face photos and Aadhaar card images. It implements defense-in-depth strictly on-device:

1. **Zero Network Access**
   - `android.permission.INTERNET` is intentionally omitted from `AndroidManifest.xml`.
   - No telemetry, analytics, crash reporting SDKs, or cloud uploads.
2. **Hardware-Backed Keystore Encryption (AES-256-GCM)**
   - `EncryptedMediaStore` generates a 256-bit AES key (`smart_school_media_key`) in `AndroidKeyStore`.
   - Every student photo, Aadhaar front image, Aadhaar back image, and face embedding vector is encrypted with a random 12-byte GCM IV before hitting disk (`filesDir/encrypted_media/`).
   - Files are written with `MODE_PRIVATE` (inaccessible to other apps and gallery indexers; `.nomedia` marker is also placed in the folder).
3. **No OS Auto-Backup Leakage**
   - `android:allowBackup="false"` plus `backup_rules.xml` / `data_extraction_rules.xml` explicitly exclude `encrypted_media/` and `smart_school_attendance.db`.
4. **No Aadhaar Exposure in Exports**
   - Both `XlsxExporter` and `PdfExporter` accept only `StudentEntity` metadata (`name`, `designation`), attendance statuses, and fee deposit amounts. Neither Aadhaar images nor any Aadhaar identifiers are ever passed to exporters.
5. **Password-Protected Encrypted Local Backups**
   - `BackupManager` derives a 256-bit AES key via `PBKDF2WithHmacSHA256` (120,000 iterations, random 16-byte salt) and encrypts the full JSON + media ZIP payload with AES-256-GCM into a single `.ssa-backup` file chosen by the user via SAF.
6. **Delete-Data Controls**
   - Individual student: "Remove Aadhaar images only" or "Delete student & all data".
   - App Settings: "Delete all Aadhaar images across school" and "Erase all local data" (requires typed confirmation dialog).
7. **Screen Protection (Optional)**
   - `WindowManager.LayoutParams.FLAG_SECURE` is enabled on the Aadhaar preview and full-screen enrollment flows to prevent accidental screenshots/recents thumbnails.
