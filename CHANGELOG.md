# Changelog

## Unreleased

- Closing the app on HyperOS doesn't stop a transfer any more. A foreground service keeps the app running while the transfer does. It needs two more permissions, which Android grants without asking.

## 0.1.0-dev.2

- A transfer also runs when the app uses a VPN. Before, it waited for ever.
- `Purr.start` starts a waiting transfer again when `isWifiOnly` has changed.
- `Transfer.networkChanges` says when the transfer goes on over another network.

## 0.1.0-dev.1

An early version to try out. The API can still change.

- `Purr.start` starts a transfer again at once when Android makes it wait after it has stopped it.
- A notification can have a `link`, and `Purr.taps` tells the app which one someone tapped.
- The notification of a paused transfer stays after a tap.
- `Purr.stop` also ends a paused transfer and takes its notification away.
- The work says how it ended: finished, paused, failed or cancelled.
- The app can follow the state and the progress, also of a transfer that ended while it was closed.
- A transfer has an id, and hears why it has to stop.
- `Purr.support()` says what the system can do, and the settings of Android have classes of their own.
- The smallest version for Android 14 and newer: one transfer, one notification, buttons, and a Live Update from Android 16.
- An example that downloads made-up pages.
