/*
 * This is free and unencumbered software released into the public domain.
 *
 * Anyone is free to copy, modify, publish, use, compile, sell, or
 * distribute this software, either in source code form or as a compiled
 * binary, for any purpose, commercial or non-commercial, and by any
 * means.
 *
 * For more information, please refer to <https://unlicense.org>
 */

/*
 * Child device created by the Rehlko Generator Connect app. Read-only status
 * device - all API calls are proxied back to the parent app, which owns the
 * authenticated Kohler Energy Management session. See RehlkoConnectApp.groovy
 * for the actual HTTP/token handling.
 */

metadata {
    definition(name: "Rehlko Generator", namespace: "jlslate", author: "jlslate (slate)") {
        capability "Refresh"
        capability "Sensor"

        attribute "status", "string"
        attribute "engineState", "string"
        attribute "powerSource", "string"
        attribute "switchState", "string"
        attribute "isConnected", "string"
        attribute "engineOilPressureOk", "string"
        attribute "engineSpeedRpm", "number"
        attribute "engineOilPressurePsi", "number"
        attribute "engineCoolantTempF", "number"
        attribute "batteryVoltageV", "number"
        attribute "lubeOilTempF", "number"
        attribute "controllerTempF", "number"
        attribute "engineCompartmentTempF", "number"
        attribute "engineFrequencyHz", "number"
        attribute "totalOperationHours", "number"
        attribute "totalRuntimeHours", "number"
        attribute "runtimeSinceLastMaintenanceHours", "number"
        attribute "deviceIpAddress", "string"
        attribute "utilityVoltageV", "number"
        attribute "generatorVoltageAvgV", "number"
        attribute "generatorLoadW", "number"
        attribute "generatorLoadPercent", "number"
        attribute "lastRanTimestamp", "string"
        attribute "lastMaintenanceTimestamp", "string"
        attribute "nextMaintenanceTimestamp", "string"
        attribute "nextExerciseTimestamp", "string"
    }
}

def installed() {
    refresh()
}

def updated() { }

def refresh() {
    parent?.componentRefresh(device)
}
