// SPDX-License-Identifier: Apache-2.0

import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:purr/purr.dart';

@pragma('vm:entry-point')
void work() {}

void main() {
  final messenger =
      TestWidgetsFlutterBinding.ensureInitialized().defaultBinaryMessenger;
  const app = MethodChannel('com.getbayun.purr/app');
  const transferChannel = MethodChannel('com.getbayun.purr/transfer');
  const notice = TransferNotice(title: 'Book');

  /// What Android does when it tells the transfer something.
  Future<void> tell(String method, [String? argument]) =>
      messenger.handlePlatformMessage(
        transferChannel.name,
        transferChannel.codec.encodeMethodCall(MethodCall(method, argument)),
        (_) {},
      );

  group('start', () {
    test('sends the function and the notification', () async {
      late Map<Object?, Object?> sent;
      messenger.setMockMethodCallHandler(app, (call) async {
        sent = call.arguments as Map<Object?, Object?>;
        return 'started';
      });
      final result = await Purr.start(
        work,
        notice: const TransferNotice(
          title: 'Book',
          text: '1 of 4',
          progress: .25,
          actions: [TransferAction('pause', 'Pause')],
        ),
        channelName: 'Downloads',
        input: 'x',
        isWifiOnly: true,
      );
      expect(result, StartResult.started);
      expect(sent['entryPoint'], isNonZero);
      expect(sent['input'], 'x');
      expect(sent['isWifiOnly'], true);
      expect(jsonDecode(sent['notice']! as String), {
        'title': 'Book',
        'text': '1 of 4',
        'progress': .25,
        'shortText': null,
        'icon': '',
        'isLive': true,
        'actions': [
          {'id': 'pause', 'label': 'Pause'},
        ],
      });
    });

    test('refuses a function that Android could not find', () {
      void local() {}
      expect(
        () => Purr.start(local, notice: notice, channelName: 'Downloads'),
        throwsArgumentError,
      );
    });

    test('says when the platform is not supported', () async {
      messenger.setMockMethodCallHandler(app, null);
      expect(
        await Purr.start(work, notice: notice, channelName: 'Downloads'),
        StartResult.unsupported,
      );
      expect(await Purr.isRunning(), false);
    });
  });

  group('runTransfer', () {
    late List<MethodCall> calls;
    setUp(() {
      calls = [];
      messenger.setMockMethodCallHandler(transferChannel, (call) async {
        calls.add(call);
        return call.method == 'ready' ? 'input' : null;
      });
    });

    test('ends with the notification that the work returns', () async {
      await runTransfer((transfer) async {
        expect(transfer.input, 'input');
        await transfer.show(notice);
        return const TransferNotice(title: 'Ready');
      });
      expect(calls.map((call) => call.method), ['ready', 'show', 'finish']);
      expect(calls.last.arguments, contains('Ready'));
    });

    test('ends the task also after an error', () async {
      await expectLater(
        runTransfer((_) => throw const FormatException()),
        throwsFormatException,
      );
      expect(calls.last.method, 'finish');
      expect(calls.last.arguments, isNull);
    });

    test('hears buttons and the end', () async {
      await runTransfer((transfer) async {
        // Before anyone listens.
        await tell('action', 'pause');
        expect(await transfer.actions.first, 'pause');
        expect(transfer.isStopped, false);
        await tell('stop');
        await tell('stop');
        await transfer.stopped;
        expect(transfer.isStopped, true);
        return null;
      });
    });
  });
}
