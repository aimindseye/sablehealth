package io.github.aimindseye.sablehealth

import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import org.junit.Test

class ProvenanceMetadataLabelsTest {
    @Test
    fun readableStatusesNeverImplyVerifiedIdentity() {
        check(provenanceHeaderLabel("Sleep: COMPLETE") == "Sleep · Checked")
        check(provenanceHeaderLabel("Steps: PARTIAL") == "Steps · Partial (page limit)")
        check(provenanceHeaderLabel("HRV: READ_ERROR") == "HRV · Read error")
        check(provenanceHeaderLabel("SpO2: NOT_GRANTED") == "SpO2 · Access not granted")
        check(provenanceHeaderLabel("Unavailable") == "Unavailable")
        check(provenanceDetailsLabel("NO_RECORDS") == "No records returned")
        check(
            provenanceDetailsLabel("writer=Gadgetbridge device=MISSING type=Ring method=Unknown") ==
                "Writer: Gadgetbridge\nDevice: Not supplied\nType: Ring\nMethod: Unknown",
        )
    }

    @Test
    fun fixedDeviceAndRecordingLabels() {
        val types =
            mapOf(
                null to "MISSING",
                Device.TYPE_UNKNOWN to "Unknown",
                Device.TYPE_RING to "Ring",
                Device.TYPE_WATCH to "Watch",
                Device.TYPE_PHONE to "Phone",
                Device.TYPE_FITNESS_BAND to "Fitness band",
                Device.TYPE_CHEST_STRAP to "Chest strap",
                Device.TYPE_SCALE to "Scale",
                -1 to "Other",
            )
        types.forEach { (type, label) -> check(provenanceDeviceType(type) == label) }
        val methods =
            mapOf(
                Metadata.RECORDING_METHOD_UNKNOWN to "Unknown",
                Metadata.RECORDING_METHOD_ACTIVELY_RECORDED to "Active",
                Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED to "Automatic",
                Metadata.RECORDING_METHOD_MANUAL_ENTRY to "Manual",
                -1 to "Other",
            )
        methods.forEach { (method, label) -> check(provenanceRecordingMethod(method) == label) }
        check(
            provenanceSections("Sleep: COMPLETE\nNO_RECORDS\n\nSteps: PARTIAL\nmetadata") ==
                listOf("Sleep: COMPLETE" to "NO_RECORDS", "Steps: PARTIAL" to "metadata"),
        )
        check(provenanceSections("").isEmpty())
        check(provenanceSections("Read error") == listOf("Read error" to ""))
    }
}
