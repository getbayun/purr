// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

const _channel = MethodChannel('com.getbayun.purr/transfer');

/// How the work of a transfer ended.
///
/// The `notice` of a result takes the place of the one with the progress.
/// Without it the notification goes away.
@immutable
class TransferResult {
  /// Everything is done.
  const new finished([this.notice]) : status = TransferStatus.finished;

  /// A person wants to go on later. The app starts it again then.
  const new paused([this.notice]) : status = TransferStatus.paused;

  /// It can't go on.
  const new failed([this.notice]) : status = TransferStatus.failed;

  /// A person doesn't want it any more.
  const new cancelled() : status = TransferStatus.stopped, notice = null;

  /// What [Purr.state] says from now on.
  final TransferStatus status;

  /// What stays in the notifications.
  final TransferNotice? notice;
}

/// The transfer, seen from the function that does the work.
abstract interface class Transfer {
  /// What the app gave to [Purr.start].
  String get id;

  /// What the app gave to [Purr.start].
  String get input;

  /// The [TransferAction.id] of every button that someone presses.
  Stream<String> get actions;

  /// Says that the transfer goes on over another network, for example mobile
  /// data instead of Wi-Fi. Connections from before can be dead without an
  /// error, so the function should open them again.
  Stream<void> get networkChanges;

  /// Completes when the transfer has to stop. The function should save what it
  /// has and end at once. The system decides how long it waits: on Android 3
  /// seconds.
  Future<StopReason> get stopped;

  /// Whether [stopped] has completed.
  bool get isStopped;

  /// Changes the notification and the state that the app sees. It can be called
  /// often: about two changes a second get through, and always the last one.
  Future<void> show(TransferNotice notice);
}

/// A transfer that the system runs, heard through a channel.
class _ChannelTransfer implements Transfer {
  final _actions = StreamController<String>();
  final _networkChanges = StreamController<void>.broadcast();
  final _stopped = Completer<StopReason>();

  @override
  late final String id;

  @override
  late final String input;

  @override
  Stream<String> get actions => _actions.stream;

  @override
  Stream<void> get networkChanges => _networkChanges.stream;

  @override
  Future<StopReason> get stopped => _stopped.future;

  @override
  bool get isStopped => _stopped.isCompleted;

  @override
  Future<void> show(TransferNotice notice) =>
      _channel.invokeMethod('show', notice._toJson());

  Future<void> start() async {
    _channel.setMethodCallHandler(_hear);
    final given = await _channel.invokeMapMethod<String, String>('ready');
    id = given!['id']!;
    input = given['input']!;
  }

  Future<void> finish(TransferResult result) => _channel.invokeMethod(
    'finish',
    {'status': result.status.name, 'notice': result.notice?._toJson()},
  );

  Future<void> _hear(MethodCall call) async {
    switch (call.method) {
      case 'action':
        _actions.add(call.arguments as String);
      case 'network':
        _networkChanges.add(null);
      case 'stop' when !isStopped:
        _stopped.complete(StopReason.values.byName(call.arguments as String));
    }
  }
}

/// Does the work of a transfer. Call it from the function given to
/// [Purr.start].
///
/// The transfer lasts as long as [body], and its result says how it ended. An
/// error counts as [TransferResult.failed]. After [Transfer.stopped] the result
/// doesn't matter.
Future<void> runTransfer(
  Future<TransferResult> Function(Transfer transfer) body,
) async {
  WidgetsFlutterBinding.ensureInitialized();
  DartPluginRegistrant.ensureInitialized();
  final transfer = _ChannelTransfer();
  var result = const TransferResult.failed();
  try {
    await transfer.start();
    result = await body(transfer);
  } finally {
    // Also after an error. Otherwise the task would run without doing anything.
    await transfer.finish(result);
  }
}
