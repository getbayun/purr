<p align="center">
  <img src="https://raw.githubusercontent.com/getbayun/purr/main/assets/logo/purr.png" alt="" width="160">
</p>

# purr

Notifications with progress for downloads and uploads in Flutter, also when the app is closed.

> **Status: the plan is ready, the code isn't.** There is nothing to install yet.

A cat purrs when all is well. A transfer in the background should be like that: you can check on it at a glance, and it doesn't ask for attention.

## Why another package

On Android 14 and newer, a long download that a person starts has to show a notification, and that notification belongs to the download. Packages that draw notifications usually post them on their own. Packages that download show one of their own, with few things to change. Together they give two notifications for one download.

purr prepares a notification that the download itself can own.

## Planned for Android

- a title, a text such as "12 of 40 pages", a progress bar and a short text in the status bar
- a [Live Update](https://developer.android.com/develop/ui/views/notifications/live-update) where the phone allows it, and an ordinary notification with a progress bar everywhere else
- buttons such as Pause and Cancel that also work when the app is closed
- states: running, paused with a reason, finished, failed
- a notification that someone swiped away doesn't come back

Every text comes from your app, so it can be in any language.

iOS comes later. Since iOS 26 the system has [tasks of a similar kind](https://developer.apple.com/documentation/backgroundtasks/bgcontinuedprocessingtask) and shows their progress by itself.

## What it won't do

purr doesn't keep a queue and doesn't decide what to download. It is made for [Bayun](https://github.com/getbayun/bayun), but knows nothing about it, and any app can use it.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Report security problems [in private](https://github.com/getbayun/purr/security/advisories/new).

## License

[Apache 2.0](LICENSE). The logo in `assets/logo/` isn't covered by it, and the code of conduct is under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
