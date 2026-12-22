package com.smartschool.attendance.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.smartschool.attendance.data.local.dao.AttendanceDao
import com.smartschool.attendance.data.local.dao.ClassDao
import com.smartschool.attendance.data.local.dao.FeeDepositDao
import com.smartschool.attendance.data.local.dao.StudentDao
import com.smartschool.attendance.data.local.entity.AttendanceEntity
import com.smartschool.attendance.data.local.entity.ClassEntity
import com.smartschool.attendance.data.local.entity.FeeDepositEntity
import com.smartschool.attendance.data.local.entity.StudentEntity

@Database(
    entities = [
        ClassEntity::class,
        StudentEntity::class,
        AttendanceEntity::class,
        FeeDepositEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun studentDao(): StudentDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun feeDepositDao(): FeeDepositDao

    companion object {
        const val DB_NAME = "smart_school_attendance.db"
    }
}
