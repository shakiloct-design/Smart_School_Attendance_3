package com.smartschool.attendance.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Provider

/**
 * Seeds Class 7-A and the exact October 2026 sample dataset from ATTENDNC_FORMAT_ce706755.bmp:
 * - RAHUL (MON): 26.0 | ₹1000
 * - SURESH (STU): 1.0 | ₹400
 * - KAMLESH (STU): 25.0 | ₹1000
 * - ASHOK (STU): 17.5 (H on Oct 14) | ₹1000
 * - RAJU (STU): 1.0 | ₹400
 * - RAJA (STU): 16.5 (H on Oct 17) | ₹1000
 * - RAMU (STU): 1.0 | ₹400
 * Total Present = 88.0 | Total Fee Deposit = ₹5200
 */
class DatabaseSeedCallback(
    private val databaseProvider: Provider<AttendanceDatabase>
) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        CoroutineScope(Dispatchers.IO).launch {
            seedDemoData(databaseProvider.get())
        }
    }

    companion object {
        suspend fun seedDemoData(database: AttendanceDatabase) {
            val classDao = database.classDao()
            if (classDao.getAllClasses().isNotEmpty()) return

            val classId = classDao.insert(
                com.smartschool.attendance.data.local.entity.ClassEntity(
                    name = "Class 7-A",
                    normalizedName = "class 7-a"
                )
            )

            data class DemoStudent(
                val name: String,
                val designation: String,
                val feeInr: Int,
                val presentDays: List<Int>,
                val halfDays: List<Int> = emptyList()
            )

            val demoStudents = listOf(
                DemoStudent(
                    name = "RAHUL",
                    designation = "MONITOR",
                    feeInr = 1000,
                    presentDays = listOf(1, 2, 3, 5, 6, 7, 8, 9, 10, 12, 13, 14, 15, 16, 17, 19, 20, 21, 22, 23, 24, 26, 27, 28, 29, 30)
                ),
                DemoStudent(
                    name = "SURESH",
                    designation = "STUDENT",
                    feeInr = 400,
                    presentDays = listOf(22)
                ),
                DemoStudent(
                    name = "KAMLESH",
                    designation = "STUDENT",
                    feeInr = 1000,
                    presentDays = listOf(1, 2, 3, 5, 6, 7, 8, 9, 10, 12, 13, 14, 15, 16, 17, 18, 20, 21, 22, 23, 24, 26, 27, 28, 29)
                ),
                DemoStudent(
                    name = "ASHOK",
                    designation = "STUDENT",
                    feeInr = 1000,
                    presentDays = listOf(13, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31),
                    halfDays = listOf(14)
                ),
                DemoStudent(
                    name = "RAJU",
                    designation = "STUDENT",
                    feeInr = 400,
                    presentDays = listOf(29)
                ),
                DemoStudent(
                    name = "RAJA",
                    designation = "STUDENT",
                    feeInr = 1000,
                    presentDays = (1..15).toList() + listOf(18),
                    halfDays = listOf(17)
                ),
                DemoStudent(
                    name = "RAMU",
                    designation = "STUDENT",
                    feeInr = 400,
                    presentDays = listOf(28)
                )
            )

            val attendanceRows = mutableListOf<com.smartschool.attendance.data.local.entity.AttendanceEntity>()
            val feeRows = mutableListOf<com.smartschool.attendance.data.local.entity.FeeDepositEntity>()

            demoStudents.forEach { demo ->
                val studentId = database.studentDao().insert(
                    com.smartschool.attendance.data.local.entity.StudentEntity(
                        classId = classId,
                        name = demo.name,
                        normalizedName = demo.name.lowercase(),
                        designation = demo.designation
                    )
                )

                demo.presentDays.forEach { day ->
                    val iso = String.format("2026-10-%02d", day)
                    attendanceRows += com.smartschool.attendance.data.local.entity.AttendanceEntity(
                        studentId = studentId,
                        classId = classId,
                        dateIso = iso,
                        status = "P",
                        source = "MANUAL"
                    )
                }

                demo.halfDays.forEach { day ->
                    val iso = String.format("2026-10-%02d", day)
                    attendanceRows += com.smartschool.attendance.data.local.entity.AttendanceEntity(
                        studentId = studentId,
                        classId = classId,
                        dateIso = iso,
                        status = "H",
                        source = "MANUAL"
                    )
                }

                feeRows += com.smartschool.attendance.data.local.entity.FeeDepositEntity(
                    studentId = studentId,
                    classId = classId,
                    dateIso = "2026-10-01",
                    monthKey = "2026-10",
                    amountInr = demo.feeInr
                )
            }

            database.attendanceDao().upsertAll(attendanceRows)
            database.feeDepositDao().upsertAll(feeRows)
        }
    }
}
