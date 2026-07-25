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
 * Talks to Kohler's Energy Management System (KEM) API - the same backend
 * used by the Kohler Energy Management mobile app (successor to OnCue/OnCue
 * Plus) for standby generators. Kohler publishes no public API, so this is a
 * reverse-engineered client modeled on the aiokem project
 * (https://github.com/kohlerlibs/aiokem), which itself powers Home
 * Assistant's official "Rehlko" integration. It can change or break without
 * warning.
 *
 * Auth is an OAuth2 password grant against Kohler's Okta tenant. The client
 * key/API key below are the app-embedded OAuth client credentials published
 * by the aiokem project (extracted from the mobile app binary) - not a
 * per-user secret. Only the email/password entered below are yours.
 *
 * This only exposes read-only status/telemetry. As of this writing there is
 * no confirmed API for remote start/stop or exercise scheduling.
 */

import groovy.transform.Field

@Field static final String AUTH_URL = "https://kohler-homeenergy.okta.com/oauth2/default/v1/token"
@Field static final String CLIENT_KEY = "MG9hMXFpY3BkYWdLaXdFekYxZDg6d3Raa1FwNlY1T09vMW9PcjhlSFJHTnFBWEY3azZJaXhtWGhINHZjcnU2TWwxSnRLUE5obXdsMEN1MGlnQkVIRg=="
@Field static final String API_KEY = "pgH7QzFHJx4w46fI~5Uzi4RvtTwlEXp"
@Field static final String API_BASE = "https://api.hems.rehlko.com"
@Field static final String HOMES_PATH = "/kem/api/v3/homeowner/homes"
@Field static final String TOKEN_SCOPE = "openid profile offline_access email"

definition(
    name: "Rehlko Generator Connect",
    namespace: "jlslate",
    author: "jlslate (slate)",
    description: "Links a Kohler/Rehlko Energy Management account to Hubitat for standby generator status monitoring",
    category: "Convenience",
    iconUrl: "",
    iconX2Url: "",
    iconX3Url: ""
)

preferences {
    page(name: "mainPage")
}

def mainPage() {
    dynamicPage(name: "mainPage", title: "Rehlko Generator Connect", install: canInstall(), uninstall: true) {
        section("Kohler Energy Management Account") {
            input name: "rehlkoEmail", type: "text", title: "Email", required: true, submitOnChange: true
            input name: "rehlkoPassword", type: "password", title: "Password", required: true, submitOnChange: true
        }
        section("Connect") {
            input name: "btnConnect", type: "button", title: state.authenticated ? "Reconnect / Refresh Generators" : "Connect"
            if (state.flowError) paragraph "<span style='color:red'>${state.flowError}</span>"
            if (state.authenticated) paragraph "<span style='color:green'>Connected to Kohler Energy Management.</span>"
        }
        if (allDevices()) {
            section("Generators Found") {
                allDevices().each { d -> paragraph "${d.displayName ?: d.modelDisplayName ?: 'Generator'} (id ${d.id})" }
                paragraph "Click Done to create Hubitat devices for the generator(s) above."
            }
        }
        section("Options") {
            input name: "pollIntervalMinutes", type: "number", title: "Status refresh interval (minutes, minimum 5)", defaultValue: 15, range: "5..1440"
            input name: "enableLogging", type: "bool", title: "Enable debug logging", defaultValue: false
        }
    }
}

private boolean canInstall() {
    return state.authenticated && allDevices()
}

private List allDevices() {
    (state.homes ?: []).collectMany { (it.devices ?: []) as List }
}

def appButtonHandler(String btn) {
    if (btn == "btnConnect") handleConnect()
}

private void handleConnect() {
    state.flowError = null
    if (!authenticate()) return
    discoverHomes()
}

def installed() {
    log.info "Rehlko Generator Connect installed"
    initialize()
}

def updated() {
    log.info "Rehlko Generator Connect updated"
    unschedule()
    initialize()
}

def uninstalled() {
    getChildDevices()?.each { deleteChildDevice(it.deviceNetworkId) }
}

def initialize() {
    if (allDevices()) {
        createChildDevices()
        runIn(5, "scheduledPoll")
    }
}

def scheduledPoll() {
    getChildDevices()?.each { cd -> componentRefresh(cd) }
    Integer mins = (settings.pollIntervalMinutes ?: 15) as Integer
    if (mins < 5) mins = 5
    runIn(mins * 60, "scheduledPoll")
}

private void createChildDevices() {
    allDevices().each { d ->
        String dni = "rehlko-${d.id}"
        def cd = getChildDevice(dni)
        if (!cd) {
            cd = addChildDevice("jlslate", "Rehlko Generator", dni, [
                name : d.modelDisplayName ?: "Kohler Generator",
                label: d.displayName ?: "Kohler Generator ${d.id}"
            ])
        }
        cd.updateDataValue("deviceId", "${d.id}")
        cd.updateDataValue("macAddress", d.macAddress ?: "")
    }
}

/* ---------------- Component commands, called by the child driver ---------------- */

def componentRefresh(childDevice) {
    String deviceId = childDevice.getDataValue("deviceId")
    if (!deviceId) return
    def data = rehlkoGet("/kem/api/v3/devices/${deviceId}")
    if (!(data instanceof Map)) {
        logWarn "Refresh failed for generator ${deviceId}"
        return
    }
    updateAttributes(childDevice, data as Map)
}

private void updateAttributes(childDevice, Map data) {
    Map device = (data.device instanceof Map) ? data.device as Map : [:]
    Map exercise = (data.exercise instanceof Map) ? data.exercise as Map : [:]

    sendAttr(childDevice, "status", device.status)
    sendAttr(childDevice, "engineState", data.engineState)
    sendAttr(childDevice, "powerSource", data.powerSource)
    sendAttr(childDevice, "switchState", data.switchState)
    sendAttr(childDevice, "isConnected", device.isConnected)
    sendAttr(childDevice, "engineOilPressureOk", data.engineOilPressureOk)
    sendAttr(childDevice, "engineSpeedRpm", data.engineSpeedRpm)
    sendAttr(childDevice, "engineOilPressurePsi", data.engineOilPressurePsi)
    sendAttr(childDevice, "engineCoolantTempF", data.engineCoolantTempF)
    sendAttr(childDevice, "batteryVoltageV", data.batteryVoltageV)
    sendAttr(childDevice, "lubeOilTempF", data.lubeOilTempF)
    sendAttr(childDevice, "controllerTempF", data.controllerTempF)
    sendAttr(childDevice, "engineCompartmentTempF", data.engineCompartmentTempF)
    sendAttr(childDevice, "engineFrequencyHz", data.engineFrequencyHz)
    sendAttr(childDevice, "totalOperationHours", data.totalOperationHours)
    sendAttr(childDevice, "totalRuntimeHours", device.totalRuntimeHours)
    sendAttr(childDevice, "runtimeSinceLastMaintenanceHours", data.runtimeSinceLastMaintenanceHours)
    sendAttr(childDevice, "deviceIpAddress", cleanIpAddress(device.deviceIpAddress as String))
    sendAttr(childDevice, "utilityVoltageV", data.utilityVoltageV)
    sendAttr(childDevice, "generatorVoltageAvgV", data.generatorVoltageAvgV)
    sendAttr(childDevice, "generatorLoadW", data.generatorLoadW)
    sendAttr(childDevice, "generatorLoadPercent", data.generatorLoadPercent)
    sendAttr(childDevice, "lastRanTimestamp", data.lastRanTimestamp)
    sendAttr(childDevice, "lastMaintenanceTimestamp", device.lastMaintenanceTimestamp)
    sendAttr(childDevice, "nextMaintenanceTimestamp", device.nextMaintenanceTimestamp)
    sendAttr(childDevice, "nextExerciseTimestamp", exercise.nextStartTimestamp)
}

private void sendAttr(childDevice, String name, value) {
    if (value == null) return
    childDevice.sendEvent(name: name, value: value)
}

/*
 * Kohler's API sometimes returns deviceIpAddress as a raw peer socket address
 * in IPv4-mapped-IPv6 notation with an ephemeral port, e.g.
 * "[::ffff:100.100.0.74]:40476" instead of a plain dotted-quad. Strip it down
 * to just the IPv4 address; leave anything else (including a plain IPv4
 * string) unchanged.
 */
private String cleanIpAddress(String raw) {
    if (!raw) return raw
    def m = raw =~ /::ffff:(\d+\.\d+\.\d+\.\d+)/
    return m.find() ? m.group(1) : raw
}

/* ---------------- Auth/session handling ---------------- */

private boolean discoverHomes() {
    def homes = rehlkoGet(HOMES_PATH)
    if (!(homes instanceof List)) {
        state.flowError = "Could not fetch homes/devices from Kohler Energy Management"
        return false
    }
    state.homes = homes
    return true
}

private boolean authenticate() {
    if (!settings.rehlkoEmail || !settings.rehlkoPassword) {
        state.flowError = "Enter email and password first"
        return false
    }
    return tokenRequest([
        grant_type: "password",
        username  : settings.rehlkoEmail,
        password  : settings.rehlkoPassword,
        scope     : TOKEN_SCOPE
    ])
}

private boolean ensureToken() {
    if (state.accessToken && now() < ((state.tokenExpiresAt ?: 0L) as Long) - 60000L) return true
    if (state.refreshToken) {
        boolean ok = tokenRequest([grant_type: "refresh_token", refresh_token: state.refreshToken, scope: TOKEN_SCOPE])
        if (ok) return true
    }
    return authenticate()
}

private boolean tokenRequest(Map body) {
    Map params = [
        uri              : AUTH_URL,
        headers          : ["Accept": "application/json", "Authorization": "Basic ${CLIENT_KEY}"],
        body             : body,
        requestContentType: "application/x-www-form-urlencoded",
        timeout          : 20
    ]
    try {
        boolean ok = false
        httpPost(params) { resp ->
            def data = resp.data
            if (resp.status == 200 && data?.access_token) {
                state.accessToken = data.access_token
                state.refreshToken = data.refresh_token ?: state.refreshToken
                state.tokenExpiresAt = now() + (((data.expires_in ?: 3600) as Long) * 1000L)
                state.authenticated = true
                state.flowError = null
                ok = true
            }
        }
        return ok
    } catch (groovyx.net.http.HttpResponseException e) {
        logWarn "Token request failed: HTTP ${e.statusCode}"
        state.flowError = "Login failed (HTTP ${e.statusCode}) - check email/password"
        state.authenticated = false
        return false
    } catch (Exception e) {
        logWarn "Token request failed: ${e.message}"
        state.flowError = "Login failed: ${e.message}"
        state.authenticated = false
        return false
    }
}

private def rehlkoGet(String path, boolean retried = false) {
    if (!ensureToken()) return null
    Map params = [
        uri    : API_BASE + path,
        headers: [apikey: API_KEY, "Authorization": "bearer ${state.accessToken}"],
        timeout: 25
    ]
    try {
        def result = null
        httpGet(params) { resp -> result = resp.data }
        return result
    } catch (groovyx.net.http.HttpResponseException e) {
        if (e.statusCode == 401 && !retried && authenticate()) return rehlkoGet(path, true)
        logWarn "GET ${path} failed: HTTP ${e.statusCode}"
        return null
    } catch (Exception e) {
        logWarn "GET ${path} failed: ${e.message}"
        return null
    }
}

private void logDebug(String msg) {
    if (enableLogging) log.debug msg
}

private void logWarn(String msg) {
    log.warn msg
}
