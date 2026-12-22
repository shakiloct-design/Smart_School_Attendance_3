# Room Database Schema — Smart School Attendance

Database name: `smart_school_attendance.db`  
Version: `1` (SQLite via Room 2.6.1, WAL mode enabled, foreign keys enforced)

## Entity Relationship Overview

```text
classes (1) ────────< (N) students (1) ────────< (N) attendance
                                   (1) ────────< (N) fee_deposits
```

All child tables use `ON DELETE CASCADE` so deleting a class cleanly removes its students, attendance records, and fee deposits (while `EncryptedMediaStore.deleteStudentMedia()` shreds the encrypted face and Aadhaar image files on disk before removing the rows).

---

## 1. `classes` (`ClassEntity`)

| Column | SQL Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `INTEGER` | `PRIMARY KEY AUTOINCREMENT` | |
| `name` | `TEXT` | `NOT NULL` | Display name, e.g., `Class 7-A` |
| `normalizedName` | `TEXT` | `NOT NULL UNIQUE` | Lowercase trimmed key for duplicate check |
| `isArchived` | `INTEGER` | `NOT NULL DEFAULT 0` | Soft archive flag (`0` = active, `1` = archived) |
| `createdAt` | `INTEGER` | `NOT NULL` | Epoch millis |
| `updatedAt` | `INTEGER` | `NOT NULL` | Epoch millis |

Indices:
- `UNIQUE INDEX idx_classes_normalized_name ON classes(normalizedName)`

---

## 2. `students` (`StudentEntity`)

| Column | SQL Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `INTEGER` | `PRIMARY KEY AUTOINCREMENT` | |
| `classId` | `INTEGER` | `NOT NULL`, `FK -> classes(id) ON DELETE CASCADE` | |
| `name` | `TEXT` | `NOT NULL` | Display name, e.g., `RAHUL` |
| `normalizedName` | `TEXT` | `NOT NULL` | Lowercase trimmed name |
| `designation` | `TEXT` | `NOT NULL` | Enum: `MONITOR`, `STUDENT`, `HEAD_BOY`, `HEAD_GIRL` |
| `photoPath` | `TEXT` | `NULLABLE` | Relative filename inside `filesDir/encrypted_media/` (AES-256-GCM encrypted) |
| `aadhaarFrontPath` | `TEXT` | `NULLABLE` | Encrypted front Aadhaar image filename (never exported) |
| `aadhaarBackPath` | `TEXT` | `NULLABLE` | Encrypted back Aadhaar image filename (never exported) |
| `faceEmbeddingEncrypted` | `BLOB` | `NULLABLE` | AES-256-GCM encrypted float32 vector (IV + ciphertext + GCM tag) |
| `embeddingModelId` | `TEXT` | `NULLABLE` | e.g., `mobilefacenet-v1` or `landmark-geo-v1` |
| `isActive` | `INTEGER` | `NOT NULL DEFAULT 1` | |
| `createdAt` | `INTEGER` | `NOT NULL` | Epoch millis |

Indices:
- `UNIQUE INDEX idx_students_class_name ON students(classId, normalizedName)` (prevents duplicate student names inside the same class)
- `INDEX idx_students_class_id ON students(classId)`
- `INDEX idx_students_name ON students(name)` (speeds up search)

> **Privacy note:** Aadhaar numbers are **not** stored anywhere in the schema.

---

## 3. `attendance` (`AttendanceEntity`)

| Column | SQL Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `INTEGER` | `PRIMARY KEY AUTOINCREMENT` | |
| `studentId` | `INTEGER` | `NOT NULL`, `FK -> students(id) ON DELETE CASCADE` | |
| `classId` | `INTEGER` | `NOT NULL`, `FK -> classes(id) ON DELETE CASCADE` | Denormalized for fast monthly class queries |
| `dateIso` | `TEXT` | `NOT NULL` | ISO-8601 date `YYYY-MM-DD`, e.g., `2026-10-14` |
| `status` | `TEXT` | `NOT NULL` | Enum code: `P`, `A`, `H`, `L` |
| `source` | `TEXT` | `NOT NULL` | `FACE_SCAN` or `MANUAL` |
| `confidenceScore` | `REAL` | `NULLABLE` | Cosine similarity when marked by face scan |
| `updatedAt` | `INTEGER` | `NOT NULL` | Epoch millis |

Indices:
- `UNIQUE INDEX idx_attendance_student_date ON attendance(studentId, dateIso)` (guarantees a student cannot be marked twice on the same date)
- `INDEX idx_attendance_class_date ON attendance(classId, dateIso)`

---

## 4. `fee_deposits` (`FeeDepositEntity`)

| Column | SQL Type | Constraints | Notes |
| --- | --- | --- | --- |
| `id` | `INTEGER` | `PRIMARY KEY AUTOINCREMENT` | |
| `studentId` | `INTEGER` | `NOT NULL`, `FK -> students(id) ON DELETE CASCADE` | |
| `classId` | `INTEGER` | `NOT NULL`, `FK -> classes(id) ON DELETE CASCADE` | |
| `dateIso` | `TEXT` | `NOT NULL` | ISO-8601 date `YYYY-MM-DD` |
| `monthKey` | `TEXT` | `NOT NULL` | `YYYY-MM`, e.g., `2026-10` for fast monthly sums |
| `amountInr` | `INTEGER` | `NOT NULL DEFAULT 0` | Whole Indian Rupees (`>= 0`) |
| `updatedAt` | `INTEGER` | `NOT NULL` | Epoch millis |

Indices:
- `UNIQUE INDEX idx_fee_student_date ON fee_deposits(studentId, dateIso)`
- `INDEX idx_fee_class_month ON fee_deposits(classId, monthKey)`

---

## Seed Demo Data (`Class 7-A | OCTOBER 2026`)

Matches the attached reference spreadsheet (`ATTENDNC_FORMAT_ce706755.bmp`):

| S. No | Name | Des. | Present / Half-Day (`H` = 0.5) | Total Present | Fee Deposit (₹) |
| --- | --- | --- | --- | ---: | ---: |
| 1 | RAHUL | MON | 26 × `P` | 26.0 | 1000 |
| 2 | SURESH | STU | 1 × `P` (Oct 22) | 1.0 | 400 |
| 3 | KAMLESH | STU | 25 × `P` | 25.0 | 1000 |
| 4 | ASHOK | STU | 17 × `P`, 1 × `H` (Oct 14) | 17.5 | 1000 |
| 5 | RAJU | STU | 1 × `P` (Oct 29) | 1.0 | 400 |
| 6 | RAJA | STU | 16 × `P`, 1 × `H` (Oct 17) | 16.5 | 1000 |
| 7 | RAMU | STU | 1 × `P` (Oct 28) | 1.0 | 400 |
| **TOTAL** | | | | **88.0** | **5200** |
