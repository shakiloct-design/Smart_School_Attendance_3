# Test Cases — Smart School Attendance

## Automated Unit Tests (`app/src/test/...`)

| ID | File | Case | Expected Result |
| --- | --- | --- | --- |
| UT-01 | `DesignationTest.kt` | Designation short codes | `MONITOR -> MON`, `STUDENT -> STU`, `HEAD_BOY -> HBY`, `HEAD_GIRL -> HGR` |
| UT-02 | `CalendarUtilsTest.kt` | Actual days in month (standard & leap years) | Feb 2024 = 29, Feb 2025 = 28, Feb 2026 = 28, Feb 2028 = 29, Oct 2026 = 31, Apr 2026 = 30 |
| UT-03 | `CalendarUtilsTest.kt` | Sunday shading indices for Oct 2026 | Days `4, 11, 18, 25` marked as Sunday |
| UT-04 | `AttendanceCalculatorTest.kt` | `H` counts as `0.5` (half-day enabled) | Seed Class 7-A totals: RAHUL=26.0, ASHOK=17.5, RAJA=16.5, TOTAL=88.0, FEE=5200 |
| UT-05 | `AttendanceCalculatorTest.kt` | `H` counts as `0.0` (holiday mode) | ASHOK=17.0, RAJA=16.0, TOTAL=87.0 |
| UT-06 | `AttendanceCalculatorTest.kt` | Fee validation | Blank or `"0"` parses to `0`; negative values rejected |
| UT-07 | `XlsxExporterTest.kt` | OpenXML spreadsheet integrity | Valid ZIP containing `[Content_Types].xml`, `xl/styles.xml`, `xl/worksheets/sheet1.xml`, title `CLASS: 7-A | OCTOBER 2026`, exact day columns, `=SUM(...)` formulas |

## Instrumented Room Tests (`app/src/androidTest/...`)

| ID | File | Case | Expected Result |
| --- | --- | --- | --- |
| IT-01 | `AttendanceDaoTest.kt` | Duplicate class name rejected | Inserting `"class 7-a"` when `"Class 7-A"` exists fails / throws constraint violation |
| IT-02 | `AttendanceDaoTest.kt` | Duplicate student name in same class rejected | Inserting `"rahul"` into Class 7-A when `"RAHUL"` exists fails; allowed in Class 7-B |
| IT-03 | `AttendanceDaoTest.kt` | Duplicate attendance guard on same date | `insertAttendanceIfAbsent` returns `-1L` when student already marked on date |
| IT-04 | `AttendanceDaoTest.kt` | Cascade delete | Deleting a class removes its students, attendance, and fee deposits |
| IT-05 | `AttendanceDaoTest.kt` | Monthly fee aggregation | Sum of multiple partial deposits in `2026-10` equals exact total |

## Manual QA Matrix

| ID | Flow | Steps | Expected |
| --- | --- | --- | --- |
| QA-01 | Camera Permission Rationale | Tap "Capture Photo" first time | Shows clear explanation before OS prompt; denying twice shows "Open Settings" |
| QA-02 | Camera Unavailable | Launch on emulator/device without camera | Displays friendly inline error and enables Manual Attendance fallback |
| QA-03 | Aadhaar Dual-Side Capture | Capture front & back, retake back, save | Both encrypted files saved; preview works; Aadhaar absent from `.xlsx`/`.pdf` exports |
| QA-04 | Face Scan — No Face / Multi-Face | Point camera at wall or 2 people | Guidance chip reads "No face detected" / "Show only one face at a time" |
| QA-05 | Face Scan — Duplicate | Scan already-marked student on same day | Shows "Already marked Present today" toast; count unchanged |
| QA-06 | Face Scan — Success | Scan enrolled student in selected class | Animated green confirmation card with photo, name, designation, and `P` status |
| QA-07 | Mark All Absent & Edit | Tap "Mark All Absent", change 2 to `P`, enter ₹500 fee, save | Saved accurately; persists across app restart |
| QA-08 | Export & WhatsApp Share | Export Oct 2026 XLSX & PDF | Opens cleanly in Excel/Sheets; Sunday columns shaded; WhatsApp share intent launches |
| QA-09 | Encrypted Backup & Restore | Backup with password, wipe app data, restore with password | Wrong password rejected; correct password restores classes, students, media, attendance, fees |
| QA-10 | Hindi Locale & Dark Mode | Switch language to Hindi & theme to Dark | All labels switch cleanly (`स्मार्ट स्कूल उपस्थिति`) with high contrast |
