package com.smartschool.attendance.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartschool.attendance.ui.screens.attendance.FaceScanScreen
import com.smartschool.attendance.ui.screens.attendance.MarkAttendanceScreen
import com.smartschool.attendance.ui.screens.classes.ClassesScreen
import com.smartschool.attendance.ui.screens.dashboard.DashboardScreen
import com.smartschool.attendance.ui.screens.export.ExportScreen
import com.smartschool.attendance.ui.screens.reports.ReportsScreen
import com.smartschool.attendance.ui.screens.settings.SettingsScreen
import com.smartschool.attendance.ui.screens.students.AddStudentScreen

object Routes {
    const val DASHBOARD = "dashboard"
    const val CLASSES = "classes"
    const val ADD_STUDENT = "add_student"
    const val MARK_ATTENDANCE = "mark_attendance"
    const val FACE_SCAN = "face_scan/{classId}/{dateIso}"
    const val EXPORT = "export"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"

    fun faceScan(classId: Long, dateIso: String) = "face_scan/$classId/$dateIso"
}

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onOpenClasses = { navController.navigate(Routes.CLASSES) },
                onOpenAddStudent = { navController.navigate(Routes.ADD_STUDENT) },
                onOpenMarkAttendance = { navController.navigate(Routes.MARK_ATTENDANCE) },
                onOpenExport = { navController.navigate(Routes.EXPORT) },
                onOpenReports = { navController.navigate(Routes.REPORTS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.CLASSES) {
            ClassesScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ADD_STUDENT) {
            AddStudentScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.MARK_ATTENDANCE) {
            MarkAttendanceScreen(
                onBack = { navController.popBackStack() },
                onStartFaceScan = { classId, dateIso ->
                    navController.navigate(Routes.faceScan(classId, dateIso))
                }
            )
        }
        composable(
            route = Routes.FACE_SCAN,
            arguments = listOf(
                navArgument("classId") { type = NavType.LongType },
                navArgument("dateIso") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val classId = backStackEntry.arguments?.getLong("classId") ?: return@composable
            val dateIso = backStackEntry.arguments?.getString("dateIso") ?: return@composable
            FaceScanScreen(
                classId = classId,
                dateIso = dateIso,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.EXPORT) {
            ExportScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.REPORTS) {
            ReportsScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
