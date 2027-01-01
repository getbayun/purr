# Roadmap

purr runs one long task with one notification, and the code that downloads is yours. That idea fits more systems than Android, but not every system allows the same things. The plans below come from the documentation of each system. So far only Android has been tried on a device.

The [project](https://github.com/orgs/getbayun/projects/2) shows what is being worked on, and the [milestones](https://github.com/getbayun/purr/milestones) hold the details.

## What each system allows

| System | When the app is closed | Who draws the progress | Buttons | Goes on by itself |
| --- | --- | --- | --- | --- |
| Android 14 and newer | goes on | purr, as a [Live Update](https://developer.android.com/develop/ui/views/notifications/live-update) from Android 16 | up to three | yes, when the network is back |
| Android 7 to 13 | goes on | purr | up to three | purr has to take care of it |
| iOS 26 and newer | goes on in the background, but [ends when the app is closed in the app switcher](https://developer.apple.com/documentation/backgroundtasks/performing-long-running-tasks-on-ios-and-ipados) | the system | only the one of the system | no, the app has to be opened |
| macOS | needs the program | purr, on the Dock icon | in ordinary notifications | after the next start |
| Windows | needs the program | purr, in a [notification](https://learn.microsoft.com/en-us/windows/apps/develop/notifications/app-notifications/toast-progress-bar) and on the taskbar | yes | after the next start |
| Linux | needs the program | purr, on the icon where the desktop supports it | depends on the desktop | after the next start |

On desktops the program can go on without a window, if the app wants that.

## Versions

| Version | What it brings | Ready when |
| --- | --- | --- |
| 0.1 | Android 14 and newer, with an API that other systems can use too | Bayun downloads through purr on a tablet and a phone |
| 0.2 | Android 7 to 13, several transfers at once, tools for finding problems | the same example works on an old and a new Android |
| 0.3 | Windows and Linux | progress shows on Windows 11, GNOME and KDE, and closing the window breaks no files |
| 0.4 | macOS | it works on a real Mac, also with the window hidden |
| 0.5 | iOS 26 and newer | a transfer goes on on a real iPhone with the screen locked |
| 1.0 | a stable API and full documentation | the API has proved itself on Android, iOS and at least one desktop system |

iOS and macOS come late because we have no Apple devices. If you have one and want to help with testing, iOS can come sooner. Please open an issue.

## What purr won't do

- **Download files or keep a queue.** That is the work of your app, or of a package made for it.
- **Start by itself at a set time.** These tasks are meant for something that a person started.
- **Pretend that every system is the same.** Your app will be able to ask what works.
- **Run in the browser.** [Background Fetch](https://caniuse.com/mdn-api_backgroundfetchmanager_fetch) doesn't work in Firefox and Safari, and it doesn't run your code.
- **Support iOS before 26.** There the system downloads files without your code, which is a different idea.
