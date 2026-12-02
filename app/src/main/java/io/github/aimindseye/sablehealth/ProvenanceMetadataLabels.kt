package io.github.aimindseye.sablehealth

import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata

internal fun provenanceDeviceType(type: Int?): String =
    when (type) {
        null -> "MISSING"
        Device.TYPE_UNKNOWN -> "Unknown"
        Device.TYPE_RING -> "Ring"
        Device.TYPE_WATCH -> "Watch"
        Device.TYPE_PHONE -> "Phone"
        Device.TYPE_FITNESS_BAND -> "Fitness band"
        Device.TYPE_CHEST_STRAP -> "Chest strap"
        Device.TYPE_SCALE -> "Scale"
        else -> "Other"
    }

internal fun provenanceRecordingMethod(method: Int): String =
    when (method) {
        Metadata.RECORDING_METHOD_UNKNOWN -> "Unknown"
        Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> "Active"
        Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> "Automatic"
        Metadata.RECORDING_METHOD_MANUAL_ENTRY -> "Manual"
        else -> "Other"
    }
