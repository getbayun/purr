// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

const _transfer = MethodChannel('com.getbayun.purr/transfer');

/// The transfer, seen from the function that does the work.
class Transfer {
  new _();

  final _actions = StreamController<String>();
  final _stopped = Completer<void>();

  /// What the app gave to [Purr.start].
  late final String input;

  /// The [TransferAction.id] of every button that someone presses.
  Stream<String> get actions => _actions.stream;

  /// Ends when Android or the app stops the transfer. 3 seconds are left then.
  Future<void> get stopped => _stopped.future;

  /// Whether [stopped] has ended.
  bool get isStopped => _stopped.isCompleted;

  /// Changes the notification. It can be called often: about two changes a
  /// second get through, and always the last one.
  Future<void> show(TransferNotice notice) =>
      _transfer.invokeMethod('show', notice._toJson());

  Future<void> _hear(MethodCall call) async {
    switch (call.method) {
      case 'action':
        _actions.add(call.arguments as String);
      case 'stop' when !isStopped:
        _stopped.complete();
    }
  }
}

/// Does the work of a transfer. Call it from the function given to
/// [Purr.start].
///
/// The transfer lasts as long as [body]. The notification goes away with it,
/// and the one that [body] returns, if any, takes its place.
Future<void> runTransfer(
  Future<TransferNotice?> Function(Transfer transfer) body,
) async {
  WidgetsFlutterBinding.ensureInitialized();
  DartPluginRegistrant.ensureInitialized();
  final transfer = Transfer._();
  _transfer.setMethodCallHandler(transfer._hear);
  TransferNotice? last;
  try {
    transfer.input = (await _transfer.invokeMethod<String>('ready'))!;
    last = await body(transfer);
  } finally {
    // Also after an error. Otherwise the task would run without doing anything.
    await _transfer.invokeMethod<void>('finish', last?._toJson());
  }
}
