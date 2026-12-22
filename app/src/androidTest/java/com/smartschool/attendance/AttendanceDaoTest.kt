package com.smartschool.attendance

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.smartschool.attendance.data.local.AttendanceDatabase
import com.smartschool.attendance.data.local.entity.AttendanceEntity
import com.smartschool.attendance.data.local.entity.ClassEntity
import com.smartschool.attendance.data.local.entity.FeeDepositEntity
import com.smartschool.attendance.data.local.entity.StudentEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AttendanceDaoTest {

    private lateinit var db: AttendanceDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AttendanceDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test(expected = SQLiteConstraintException::class)
    fun duplicateClassName_throwsConstraintException() = runTest {
        db.classDao().insert(ClassEntity(name = "Class 7-A", normalizedName = "class 7-a"))
        db.classDao().insert(ClassEntity(name = "class 7-a", normalizedName = "class 7-a"))
    }

    @Test(expected = SQLiteConstraintException::class)
    fun duplicateStudentNameInSameClass_throwsConstraintException() = runTest {
        val classId = db.classDao().insert(ClassEntity(name = "Class 7-A", normalizedName = "class 7-a"))
        db.studentDao().insert(StudentEntity(classId = classId, name = "RAHUL", normalizedName = "rahul", designation = "MONITOR"))
        db.studentDao().insert(StudentEntity(classId = classId, name = "Rahul", normalizedName = "rahul", designation = "STUDENT"))
    }

    @Test
    fun insertAttendanceIfAbsent_blocksDuplicateSameDayScan() = runTest {
        val classId = db.classDao().insert(ClassEntity(name = "Class 7-A", normalizedName = "class 7-a"))
        val studentId = db.studentDao().insert(
            StudentEntity(classId = classId, name = "RAHUL", normalizedName = "rahul", designation = "MONITOR")
        )

        val first = db.attendanceDao().insertIfAbsent(
            AttendanceEntity(studentId = studentId, classId = classId, dateIso = "2026-10-01", status = "P")
        )
        val second = db.attendanceDao().insertIfAbsent(
            AttendanceEntity(studentId = studentId, classId = classId, dateIso = "2026-10-01", status = "P")
        )

        assertThat(first).isGreaterThan(0L)
        assertThat(second).isEqualTo(-1L)
    }

    @Test
    fun feeAggregation_sumsMultipleDepositsInMonth() = runTest {
        val classId = db.classDao().insert(ClassEntity(name = "Class 7-A", normalizedName = "class 7-a"))
        val studentId = db.studentDao().insert(
            StudentEntity(classId = classId, name = "RAHUL", normalizedName = "rahul", designation = "MONITOR")
        )

        db.feeDepositDao().upsertAll(
            listOf(
                FeeDepositEntity(studentId = studentId, classId = classId, dateIso = "2026-10-01", monthKey = "2026-10", amountInr = 600),
                FeeDepositEntity(studentId = studentId, classId = classId, dateIso = "2026-10-15", monthKey = "2026-10", amountInr = 400)
            )
        )

        val totals = db.feeDepositDao().getMonthlyTotalsByClass(classId, "2026-10")
        assertThat(totals.first().totalAmountInr).isEqualTo(1000)
    }
}
