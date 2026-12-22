package com.smartschool.attendance

import com.google.common.truth.Truth.assertThat
import com.smartschool.attendance.domain.model.Designation
import org.junit.Test

class DesignationTest {

    @Test
    fun designationShortCodes_matchExportSpec() {
        assertThat(Designation.MONITOR.shortCode).isEqualTo("MON")
        assertThat(Designation.STUDENT.shortCode).isEqualTo("STU")
        assertThat(Designation.HEAD_BOY.shortCode).isEqualTo("HBY")
        assertThat(Designation.HEAD_GIRL.shortCode).isEqualTo("HGR")
    }

    @Test
    fun fromNameOrCode_resolvesSafely() {
        assertThat(Designation.fromNameOrCode("MON")).isEqualTo(Designation.MONITOR)
        assertThat(Designation.fromNameOrCode("HEAD_GIRL")).isEqualTo(Designation.HEAD_GIRL)
        assertThat(Designation.fromNameOrCode("unknown")).isEqualTo(Designation.STUDENT)
    }
}
