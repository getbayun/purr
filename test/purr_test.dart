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
  const android = AndroidOptions(channelName: 'Downloads');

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
        notice: TransferNotice(
          title: 'Book',
          text: '1 of 4',
          progress: .25,
          actions: const [TransferAction('pause', 'Pause')],
          link: Uri(path: '/downloads'),
          android: const AndroidNotice(shortText: '1/4'),
        ),
        id: 'book',
        android: android,
        input: 'x',
        isWifiOnly: true,
      );
      expect(result, StartResult.started);
      expect(sent['entryPoint'], isNonZero);
      expect(sent['id'], 'book');
      expect(sent['channelName'], 'Downloads');
      expect(sent['input'], 'x');
      expect(sent['isWifiOnly'], true);
      expect(jsonDecode(sent['notice']! as String), {
        'title': 'Book',
        'text': '1 of 4',
        'progress': .25,
        'link': '/downloads',
        'shortText': '1/4',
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
        () => Purr.start(local, id: 'book', notice: notice, android: android),
        throwsArgumentError,
      );
    });

    test('says when the platform is not supported', () async {
      messenger.setMockMethodCallHandler(app, null);
      expect(
        await Purr.start(work, id: 'book', notice: notice, android: android),
        StartResult.unsupported,
      );
      expect(await Purr.state(), isNull);
      expect((await Purr.support()).isSupported, false);
      final listening = Purr.states.listen(
        (_) => fail('there is nothing to tell'),
      );
      await pumpEventQueue();
      await listening.cancel();
    });
  });

  group('states', () {
    const events = EventChannel('com.getbayun.purr/states');
    const support = {'isSupported': true, 'hasActions': true};

    test('begin with the saved one and go on with the changes', () async {
      late MockStreamHandlerEventSink sink;
      messenger
        ..setMockMethodCallHandler(
          app,
          (call) async => switch (call.method) {
            'support' => support,
            'state' =>
              '{"id":"book","status":"waiting","progress":0.5,'
                  '"reason":"network"}',
            _ => null,
          },
        )
        ..setMockStreamHandler(
          events,
          MockStreamHandler.inline(onListen: (_, events) => sink = events),
        );
      final seen = <TransferState>[];
      final listening = Purr.states.listen(seen.add);
      await pumpEventQueue();
      sink.success('{"id":"book","status":"running","progress":1}');
      await pumpEventQueue();
      await listening.cancel();
      expect(seen, const [
        TransferState(
          id: 'book',
          status: TransferStatus.waiting,
          progress: .5,
          reason: StopReason.network,
        ),
        TransferState(id: 'book', status: TransferStatus.running, progress: 1),
      ]);
      expect(seen.every((state) => state.isActive), true);
    });

    test('say only what the system can do', () async {
      messenger.setMockMethodCallHandler(app, (_) async => support);
      final answer = await Purr.support();
      expect(answer.hasActions, true);
      expect(answer.resumesItself, false);
    });
  });

  test('taps tell the link of the notification', () async {
    messenger
      ..setMockMethodCallHandler(app, (_) async => {'isSupported': true})
      ..setMockStreamHandler(
        const EventChannel('com.getbayun.purr/taps'),
        MockStreamHandler.inline(
          onListen: (_, events) => events.success('/downloads'),
        ),
      );
    expect(await Purr.taps.first, Uri(path: '/downloads'));
  });

  group('runTransfer', () {
    late List<MethodCall> calls;
    setUp(() {
      calls = [];
      messenger.setMockMethodCallHandler(transferChannel, (call) async {
        calls.add(call);
        return call.method == 'ready' ? {'id': 'book', 'input': 'input'} : null;
      });
    });

    test('ends with the notification that the work returns', () async {
      await runTransfer((transfer) async {
        expect(transfer.id, 'book');
        expect(transfer.input, 'input');
        await transfer.show(notice);
        return const TransferResult.finished(TransferNotice(title: 'Ready'));
      });
      expect(calls.map((call) => call.method), ['ready', 'show', 'finish']);
      expect(calls.last.arguments, {
        'status': 'finished',
        'notice': contains('Ready'),
      });
    });

    test('ends the task also after an error', () async {
      await expectLater(
        runTransfer((_) => throw const FormatException()),
        throwsFormatException,
      );
      expect(calls.last.method, 'finish');
      expect(calls.last.arguments, {'status': 'failed', 'notice': null});
    });

    test('hears about another network', () async {
      await runTransfer((transfer) async {
        final change = transfer.networkChanges.first;
        await tell('network');
        await change;
        expect(transfer.isStopped, false);
        return const TransferResult.finished();
      });
    });

    test('hears buttons and the end', () async {
      await runTransfer((transfer) async {
        // Before anyone listens.
        await tell('action', 'pause');
        expect(await transfer.actions.first, 'pause');
        expect(transfer.isStopped, false);
        await tell('stop', 'network');
        await tell('stop', 'app');
        expect(await transfer.stopped, StopReason.network);
        expect(transfer.isStopped, true);
        return const TransferResult.paused();
      });
    });
  });
}
