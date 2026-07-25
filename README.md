# Rehlko-Generator-Connect

### Links your Kohler/Rehlko Energy Management account to Hubitat: standby generator status and telemetry.

Kohler does not publish a public API. This talks to the same undocumented
`api.hems.rehlko.com` backend the Kohler Energy Management mobile app uses
(successor to the discontinued OnCue/OnCue Plus app), modeled on the
reverse-engineering done by the [aiokem](https://github.com/kohlerlibs/aiokem)
project (which also powers Home Assistant's official Rehlko integration). It
can change or break without warning if Kohler changes their backend.

This is **read-only** - status and telemetry only. There is currently no
confirmed API for remote start/stop or exercise scheduling.

## Requirements

- Hubitat Elevation hub
- Kohler Energy Management account with at least one generator enrolled

## Install

- On GitHub, choose `RehlkoGeneratorDriver.groovy`, click **Raw**, and copy the entire text
- On the Hubitat hub, expand the **FOR DEVELOPERS** menu and select **Drivers Code**
- Select **+ Add driver**, paste the copied text, and select **Save**
- On GitHub, choose `RehlkoConnectApp.groovy`, click **Raw**, and copy the entire text
- On the Hubitat hub, select **Apps Code**
- Select **+ Add app**, paste the copied text, and select **Save**

Or install via [Hubitat Package Manager](https://hubitatpackagemanager.hubitatcommunity.com/):
choose **Install** > **From a URL**, and paste
`https://raw.githubusercontent.com/jlslate/Rehlko-Generator-Connect/main/packageManifest.json`
(this package isn't in HPM's searchable list, so use the manifest URL directly
rather than searching by name).

## Configure

- On the Hubitat hub, go to **Apps** and select **Add User App**
- Choose **Rehlko Generator Connect**
- Enter your Kohler Energy Management email/password
- Select **Connect**
- Once your generator(s) appear, set the status refresh interval and select
  **Done** to create a Hubitat device for each one

## What you get

Each generator becomes its own device with a **Refresh** command and
attributes for run status, engine state/RPM/temperatures, oil pressure (plus
an ok/not-ok flag), battery/utility/generator voltage, load (watts and
percent), frequency, total runtime/operation hours, runtime since last
maintenance, device IP address, connectivity, and last-ran/last-maintenance/
next-maintenance/next-exercise timestamps - refreshed on a configurable
interval.

## Notes

- Your email/password are entered directly into the app and used to obtain
  an OAuth token from Kohler's identity provider; they are not sent anywhere
  but Kohler's own servers
- Status refresh only pulls data already cached on Kohler's servers
