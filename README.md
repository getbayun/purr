<p align="center">
  <img src="https://raw.githubusercontent.com/getbayun/purr/main/assets/logo/purr.png" alt="" width="160">
</p>

# purr

Notifications with progress for downloads and uploads in Flutter, also when the app is closed.

> **Status: an early version.** It works on a tablet and a phone with Android 17, both with HyperOS. We haven't tried other devices yet, and the API can still change.

A cat purrs when all is well. A transfer in the background should be like that: you can check on it at a glance, and it doesn't ask for attention.

## Why another package

On Android 14 and newer, a long download that a person starts has to show a notification, and that notification belongs to the download. Packages that draw notifications usually post them on their own. Packages that download show one of their own, with few things to change. Together they give two notifications for one download.

purr turns it around. It runs one long task with one notification, and the code that downloads is yours, in Dart. The task goes on when the app is closed.

## Install

```sh
flutter pub add purr:^0.1.0-dev.2
```

It needs Android 14 or newer. On older versions `Purr.start` answers `StartResult.unsupported`, so an app for both needs another way there. The permissions are in the manifest of purr, but your app has to ask for `POST_NOTIFICATIONS`. Without it a transfer runs, but nobody sees its notification.

While a transfer runs, purr also has a foreground service of the type `dataSync`, because some phones end an app without one as soon as it is closed. Google Play asks you to [declare such a service](https://support.google.com/googleplay/android-developer/answer/13392821). If you don't want it, take `com.getbayun.purr.TransferGuard` and its two permissions out of your manifest with `tools:node="remove"`.

## How it looks in code

```dart
@pragma('vm:entry-point')
void download() => runTransfer((transfer) async {
  for (var page = 1; page <= 40; page++) {
    // Android calls this function again later.
    if (transfer.isStopped) return const TransferResult.paused();
    await fetchPage(page); // yours
    await transfer.show(TransferNotice(
      title: 'A book',
      text: '$page of 40 pages',
      progress: page / 40,
    ));
  }
  return const TransferResult.finished(
    TransferNotice(title: 'A book', text: 'Ready'),
  );
});

await Purr.start(
  download,
  id: 'a-book',
  notice: const TransferNotice(title: 'A book'),
  android: const AndroidOptions(channelName: 'Downloads'),
);

// On the screen of the app, also after it was closed and opened again.
Purr.states.listen((state) => print('${state.status} ${state.progress}'));
```

Systems differ in what they allow. `Purr.support()` says whether there are buttons, whether a transfer survives closing the app, and whether it goes on by itself.

The [example](example) has the rest: buttons, several files at once and trying again.

## What the notification can do

- a title, a text such as "12 of 40 pages", a progress bar and a short text in the status bar
- a [Live Update](https://developer.android.com/develop/ui/views/notifications/live-update) where the phone allows it, and an ordinary notification with a progress bar everywhere else
- buttons such as Pause and Cancel that also work when the app is closed
- a last notification, for example after a pause or when everything is ready
- a `link` that `Purr.taps` hands to your app, so that a tap opens the right place
- when someone swipes it away, it doesn't come back while the task runs

Every text comes from your app, so it can be in any language.

## Limits

- Android 14 or newer. Older versions come later.
- One transfer at a time. Your function can download as many files as it wants.
- It has to start while the app is on the screen. That is a rule of Android.
- When the network goes away, Android stops the task and calls your function again later. It has to go on from the files that are already there.
- Every start of the task needs a notification, also after someone swiped it away.
- Android allows the foreground service for 6 hours a day, and starts it only while the app is on the screen. Without it the transfer goes on, but on some phones closing the app can stop it until the app is opened again.

iOS comes later. Since iOS 26 the system has [tasks of a similar kind](https://developer.apple.com/documentation/backgroundtasks/bgcontinuedprocessingtask) and shows their progress by itself. The [roadmap](ROADMAP.md) shows the plans for every system.

## What it won't do

purr doesn't download anything by itself and doesn't keep a queue. It is made for [Bayun](https://github.com/getbayun/bayun), but knows nothing about it, and any app can use it.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Report security problems [in private](https://github.com/getbayun/purr/security/advisories/new).

## License

[Apache 2.0](LICENSE). The logo in `assets/logo/` isn't covered by it, and the code of conduct is under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).
