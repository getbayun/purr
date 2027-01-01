// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

/// What came out of [Purr.start].
enum StartResult {
  /// The transfer starts as soon as there is a network.
  started,

  /// One is there already, and there is only one at a time.
  alreadyRunning,

  /// Android said no, for example because the app isn't on the screen.
  refused,

  /// This isn't Android 14 or newer.
  unsupported,
}

/// Starts and stops the transfer from the app.
abstract final class Purr {
  static const _channel = MethodChannel('com.getbayun.purr/app');

  /// Starts [entryPoint] in the background.
  ///
  /// It has to be a function at the top level with
  /// `@pragma('vm:entry-point')`, which calls [runTransfer]. It runs in an
  /// isolate of its own, so it shares no memory with the app, only [input] and
  /// what is saved on the device. Android calls it again after a lost network,
  /// so it has to go on from what is already there.
  ///
  /// [notice] is shown until the first [Transfer.show]. [channelName] is the
  /// name of these notifications in the settings of Android.
  static Future<StartResult> start(
    void Function() entryPoint, {
    required TransferNotice notice,
    required String channelName,
    String input = '',
    bool isWifiOnly = false,
  }) async {
    final handle = PluginUtilities.getCallbackHandle(entryPoint);
    if (handle == null) {
      throw ArgumentError.value(
        entryPoint,
        'entryPoint',
        "has to be at the top level, with @pragma('vm:entry-point')",
      );
    }
    try {
      final result = await _channel.invokeMethod<String>('start', {
        'entryPoint': handle.toRawHandle(),
        'notice': notice._toJson(),
        'channelName': channelName,
        'input': input,
        'isWifiOnly': isWifiOnly,
      });
      return StartResult.values.byName(result!);
    } on MissingPluginException {
      return StartResult.unsupported;
    }
  }

  /// Whether a transfer runs or waits for a network.
  static Future<bool> isRunning() => _ask('isRunning');

  /// Stops the transfer, which gets [Transfer.stopped] and 3 seconds.
  ///
  /// Completes when it has ended, so its files can be deleted then.
  static Future<void> stop() => _ask('stop');

  static Future<bool> _ask(String method) async {
    try {
      return await _channel.invokeMethod<bool>(method) ?? false;
    } on MissingPluginException {
      return false;
    }
  }
}
