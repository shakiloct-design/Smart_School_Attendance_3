# Smart School Attendance (Native Android)

A production-quality, offline-first **native Android** school attendance application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Clean Architecture**, **Hilt**, **Room**, **CameraX**, **ML Kit Face Detection**, and **Android Keystore AES-256-GCM encryption**.

No web view, no cloud dependency, no `INTERNET` permission in the manifest. Runs natively on Android phones and tablets (API 26–35).

---

## Key Capabilities

1. **Class Management (`Add Class`)**
   - Create, edit, archive/unarchive, and delete classes (e.g., `Class 7-A`).
   - Case-insensitive duplicate class name prevention.
2. **Student Enrollment (`Add Student`)**
   - Mandatory class dropdown and student name with duplicate-name guard per class.
   - Designation dropdown with automatic short export codes:
     - `Monitor` → `MON`
     - `Student` → `STU`
     - `Head Boy` → `HBY`
     - `Head Girl` → `HGR`
   - CameraX capture with retake & preview for:
     - Student face photo (generates encrypted on-device face template)
     - Aadhaar card **Front** and **Back** images
   - All images are encrypted with **AES-256-GCM** using an Android Keystore master key in app-private storage (`filesDir/encrypted_media/`). Aadhaar numbers are **never** parsed, stored, or exported.
3. **Attendance Marking (`Mark Attendance`)**
   - Class & date selector (defaults to today).
   - **Start Face Attendance**: full-screen CameraX live scanner matching one face at a time against local encrypted templates for the selected class only.
   - Instant visual & animated confirmation overlay showing student photo, name, designation, and `Present (P)` badge.
   - Duplicate check prevents marking the same student twice on the same date.
   - Manual fallback: mark `P` (Present), `A` (Absent), `H` (Half-day / Holiday), or `L` (Leave).
   - **Mark All Absent**, pre-save edits, and per-student **Fee Deposit (₹)** entry (allows `0` or blank).
4. **Spreadsheet Exports & Native Sharing (`Export Attendance`)**
   - Generates **Excel-compatible `.xlsx`** (pure OOXML via `ZipOutputStream`, zero Apache POI bloat) and **vector A4 landscape `.pdf`** (`android.graphics.pdf.PdfDocument`).
   - Exact layout matching `ATTENDNC_FORMAT_ce706755.bmp`:
     - Title row: `CLASS: [Class Name] | [MONTH YEAR]`
     - Columns: `S. No | NAME | Des. | 1 .. [actual month days, leap-year aware] | Total Present | FEE DEPOSIT`
     - Sunday columns shaded (`#BFBFBF`), thin grid borders, centered day codes.
     - Final `TOTAL` row summing Total Present (`=SUM(...)`) and Fee Deposit (`=SUM(...)`).
   - Share via native Android Share Sheet (`FileProvider`), dedicated **Share to WhatsApp** shortcut, or save locally via Storage Access Framework (`CreateDocument`).
5. **Reports, Search, Backup & Settings**
   - Monthly class attendance report, student-wise attendance history, and fee deposit summary.
   - Fast student search by name.
   - Password-protected encrypted local backup & restore (`.ssa-backup`).
   - Light / Dark / System theme, **English / Hindi** language toggle (`values` / `values-hi`).
   - Configurable **H counting rule** (`H` = `0.5` Half-Day Present by default to match the attached sample sheet, or `H` = `0.0` Holiday).
   - Privacy delete controls (remove Aadhaar media only, delete student, or wipe all local data).

---

## Setup Instructions (Android Studio)

### Prerequisites
- **Android Studio Ladybug (2024.2.1)** or newer
- **JDK 17** (bundled with Android Studio)
- **Android SDK 35** (minSdk 26 / Android 8.0)

### Opening & Running
1. Extract or open the `android/SmartSchoolAttendance/` directory directly in **Android Studio** (`File > Open`).
2. Allow Gradle Sync to download Maven dependencies (Compose BOM, Room, CameraX, ML Kit Face Detection, Hilt, DataStore, Security Crypto).
3. Select a physical Android device (recommended for CameraX & face detection) or an emulator with virtual camera enabled.
4. Click **Run** (`Shift + F10`).
5. On first launch, the Room database automatically seeds **Class 7-A** and the 7 sample students (`RAHUL`, `SURESH`, `KAMLESH`, `ASHOK`, `RAJU`, `RAJA`, `RAMU`) with **October 2026** attendance & fee records matching the reference spreadsheet (`Total Present = 88.0`, `Fee Deposit = 5200`).

### Optional: Plugging in MobileFaceNet TFLite Model
Out of the box, `FaceRecognitionEngine` runs 100% offline using ML Kit Face Detection + a deterministic aligned-face luminance/gradient/landmark descriptor (`LandmarkGeometryEmbedder`) so you can enroll and test immediately without external binaries.

For production biometric accuracy across varied lighting and ages:
1. Download a quantized `mobilefacenet.tflite` (input `112x112x3` float RGB normalized `[-1, 1]`, output `192`-float L2-normalized embedding).
2. Place it at `app/src/main/assets/mobilefacenet.tflite`.
3. `TFLiteFaceEmbedder` automatically detects the asset at startup and switches to MobileFaceNet embeddings with cosine similarity threshold `0.72f`.

### Running Tests
- Unit tests (calculations, leap-year calendar, duplicate guards, XLSX XML structure, designation short codes):
  ```bash
  ./gradlew testDebugUnitTest
  ```
- Instrumented Room DAO tests (requires emulator or device):
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```

### Project Structure
```text
SmartSchoolAttendance/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/libs.versions.toml
├── docs/
│   ├── DATABASE_SCHEMA.md
│   ├── PRIVACY_SECURITY.md
│   └── TEST_CASES.md
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── values/ (strings.xml, themes.xml)
        │   │   ├── values-hi/ (strings.xml — Hindi)
        │   │   └── xml/ (file_paths.xml, backup_rules.xml, data_extraction_rules.xml)
        │   └── java/com/smartschool/attendance/
        │       ├── SmartSchoolApp.kt
        │       ├── MainActivity.kt
        │       ├── core/
        │       │   ├── camera/CameraXController.kt
        │       │   ├── export/ (XlsxExporter.kt, PdfExporter.kt, ShareHelper.kt)
        │       │   ├── ml/ (FaceRecognitionEngine.kt, FaceEmbedder.kt, TFLiteFaceEmbedder.kt)
        │       │   ├── security/ (EncryptedMediaStore.kt, BackupManager.kt)
        │       │   └── util/ (CalendarUtils.kt, AttendanceCalculator.kt)
        │       ├── data/
        │       │   ├── local/
        │       │   │   ├── AttendanceDatabase.kt
        │       │   │   ├── DatabaseSeedCallback.kt
        │       │   │   ├── entity/ (ClassEntity, StudentEntity, AttendanceEntity, FeeDepositEntity)
        │       │   │   └── dao/ (ClassDao, StudentDao, AttendanceDao, FeeDepositDao)
        │       │   ├── preferences/SettingsDataStore.kt
        │       │   └── repository/AttendanceRepositoryImpl.kt
        │       ├── di/AppModule.kt
        │       ├── domain/
        │       │   ├── model/ (Models.kt, Designation.kt, AttendanceStatus.kt)
        │       │   └── repository/AttendanceRepository.kt
        │       └── ui/
        │           ├── theme/ (Color.kt, Type.kt, Theme.kt)
        │           ├── navigation/AppNavGraph.kt
        │           ├── components/ (CommonComponents.kt, CameraPermissionGate.kt, FaceCaptureDialog.kt)
        │           └── screens/
        │               ├── dashboard/DashboardScreen.kt
        │               ├── classes/ (ClassesViewModel.kt, ClassesScreen.kt)
        │               ├── students/ (AddStudentViewModel.kt, AddStudentScreen.kt)
        │               ├── attendance/ (MarkAttendanceViewModel.kt, MarkAttendanceScreen.kt, FaceScanScreen.kt)
        │               ├── export/ (ExportViewModel.kt, ExportScreen.kt)
        │               ├── reports/ (ReportsViewModel.kt, ReportsScreen.kt)
        │               └── settings/ (SettingsViewModel.kt, SettingsScreen.kt)
        ├── test/java/com/smartschool/attendance/
        │   ├── AttendanceCalculatorTest.kt
        │   ├── CalendarUtilsTest.kt
        │   ├── DesignationTest.kt
        │   └── XlsxExporterTest.kt
        └── androidTest/java/com/smartschool/attendance/
            └── AttendanceDaoTest.kt
```
