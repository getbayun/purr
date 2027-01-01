// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

/// Where a transfer is.
enum TransferStatus {
  /// It starts as soon as the system lets it, for example when there is a
  /// network again. [TransferState.reason] says what stopped it, if anything.
  waiting,

  /// Its function runs.
  running,

  /// Its function ended with [TransferResult.paused].
  paused,

  /// Its function ended with [TransferResult.finished].
  finished,

  /// Its function ended with [TransferResult.failed] or with an error.
  failed,

  /// The app or a person ended it before its function did, or its function
  /// ended with [TransferResult.cancelled].
  stopped,
}

/// Why a transfer had to stop.
enum StopReason {
  /// The app called [Purr.stop].
  app,

  /// The network is gone, or isn't the one that [Purr.start] asked for.
  network,

  /// The system needs the device for something else.
  system,

  /// Nobody says. A person can have stopped it in the settings of the system.
  unknown,
}

/// What the app can show about a transfer.
@immutable
class TransferState {
  /// Creates a state, for example for a test.
  const new({
    required this.id,
    required this.status,
    this.progress,
    this.reason,
  });

  factory _fromJson(String json) {
    final state = jsonDecode(json) as Map<String, Object?>;
    final reason = state['reason'] as String?;
    return TransferState(
      id: state['id']! as String,
      status: TransferStatus.values.byName(state['status']! as String),
      progress: (state['progress'] as num?)?.toDouble(),
      reason: reason == null ? null : StopReason.values.byName(reason),
    );
  }

  /// What the app gave to [Purr.start].
  final String id;

  /// Where it is.
  final TransferStatus status;

  /// The last [TransferNotice.progress].
  final double? progress;

  /// Why it waits or was stopped.
  final StopReason? reason;

  /// Whether it runs or is going to run by itself.
  bool get isActive =>
      status == TransferStatus.waiting || status == TransferStatus.running;

  @override
  bool operator ==(Object other) =>
      other is TransferState &&
      other.id == id &&
      other.status == status &&
      other.progress == progress &&
      other.reason == reason;

  @override
  int get hashCode => Object.hash(id, status, progress, reason);

  @override
  String toString() =>
      'TransferState($id, ${status.name}, $progress, ${reason?.name})';
}

/// What the system under the app can do. Ask for this rather than for its name.
@immutable
class TransferSupport {
  /// Creates an answer, for example for a test.
  const new({
    this.isSupported = false,
    this.hasActions = false,
    this.survivesClosing = false,
    this.resumesItself = false,
  });

  /// Whether [Purr.start] can work at all.
  final bool isSupported;

  /// Whether the buttons of a [TransferNotice] are shown.
  final bool hasActions;

  /// Whether a transfer goes on when a person closes the app.
  final bool survivesClosing;

  /// Whether the system calls the function again after it had to stop, without
  /// anyone opening the app.
  final bool resumesItself;
}
