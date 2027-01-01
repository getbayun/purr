// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

/// What came out of [Purr.start].
enum StartResult {
  /// The transfer starts as soon as there is a network.
  started,

  /// One is there already, and there is only one at a time.
  alreadyRunning,

  /// The system said no, for example because the app isn't on the screen.
  refused,

  /// This system can't do it. See [Purr.support].
  unsupported,
}

/// The part of [Purr.start] that only Android has.
@immutable
class AndroidOptions {
  /// Creates the part for Android.
  const new({required this.channelName});

  /// The name of these notifications in the settings of the system.
  final String channelName;
}

/// Starts and stops a transfer from the app, and says how it is going.
abstract final class Purr {
  static const _channel = MethodChannel('com.getbayun.purr/app');
  static final Stream<Object?> _changes = const EventChannel(
    'com.getbayun.purr/states',
  ).receiveBroadcastStream();

  static final Stream<Object?> _taps = const EventChannel(
    'com.getbayun.purr/taps',
  ).receiveBroadcastStream();

  /// Starts [entryPoint] in the background.
  ///
  /// It has to be a function at the top level with
  /// `@pragma('vm:entry-point')`, which calls [runTransfer]. It shares no
  /// memory with the app, only [input] and what is saved on the device. The
  /// system can call it again, for example after a lost network, so it has to
  /// go on from what is already there.
  ///
  /// [id] is the app's own name for the transfer. There is one at a time for
  /// now, whatever its id.
  ///
  /// Android waits longer after every time that it has stopped a transfer. One
  /// that waits like that, with [StopReason.system], starts again at once. So
  /// does one that waits for a network, when [isWifiOnly] has changed.
  ///
  /// [notice] is shown until the first [Transfer.show].
  static Future<StartResult> start(
    void Function() entryPoint, {
    required String id,
    required TransferNotice notice,
    required AndroidOptions android,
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
    final result = await _ask<String>('start', {
      'entryPoint': handle.toRawHandle(),
      'id': id,
      'notice': notice._toJson(),
      'channelName': android.channelName,
      'input': input,
      'isWifiOnly': isWifiOnly,
    });
    return result == null
        ? StartResult.unsupported
        : StartResult.values.byName(result);
  }

  /// Stops the transfer [id], which hears of it in [Transfer.stopped].
  ///
  /// Completes when it has ended, so its files can be deleted then. Ends also a
  /// paused one, and takes its notification away.
  static Future<void> stop(String id) => _ask<void>('stop', id);

  /// The last transfer, also one that ended while the app was closed. `null`
  /// before the first one.
  static Future<TransferState?> state() async {
    final state = await _ask<String>('state');
    return state == null ? null : TransferState._fromJson(state);
  }

  /// [state] now, and then every change of it.
  static Stream<TransferState> get states => Stream.multi((listener) async {
    if (!(await support()).isSupported || listener.isClosed) return;
    final changes = _changes.listen(
      (state) => listener.add(TransferState._fromJson(state! as String)),
      onError: listener.addError,
    );
    listener.onCancel = changes.cancel;
    final now = await state();
    if (now != null && !listener.isClosed) listener.add(now);
  }, isBroadcast: true);

  /// The [TransferNotice.link] of every notification that someone taps, also of
  /// the one that started the app. Listen to it in one place.
  static Stream<Uri> get taps => Stream.multi((listener) async {
    if (!(await support()).isSupported || listener.isClosed) return;
    final taps = _taps.listen(
      (link) => listener.add(Uri.parse(link! as String)),
      onError: listener.addError,
    );
    listener.onCancel = taps.cancel;
  });

  /// What this system can do.
  static Future<TransferSupport> support() async {
    final support = await _ask<Map<Object?, Object?>>('support');
    bool can(String what) => support?[what] == true;
    return TransferSupport(
      isSupported: can('isSupported'),
      hasActions: can('hasActions'),
      survivesClosing: can('survivesClosing'),
      resumesItself: can('resumesItself'),
    );
  }

  /// `null` where there is nobody to answer.
  static Future<T?> _ask<T>(String method, [Object? arguments]) async {
    try {
      return await _channel.invokeMethod<T>(method, arguments);
    } on MissingPluginException {
      return null;
    }
  }
}
