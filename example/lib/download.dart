// SPDX-License-Identifier: Apache-2.0

import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:purr/purr.dart';

/// How many pages there are.
const pages = 200;
const _atOnce = 3;

/// What the notification shows when [done] pages are here.
TransferNotice notice(int done) => TransferNotice(
  title: 'A made-up book',
  text: '$done of $pages pages',
  progress: done / pages,
  android: AndroidNotice(shortText: '$done/$pages'),
  actions: const [
    TransferAction('pause', 'Pause'),
    TransferAction('cancel', 'Cancel'),
  ],
);

/// Runs in the background, so it gets everything from [Transfer.input].
@pragma('vm:entry-point')
void download() => unawaited(runTransfer(_download));

Future<TransferResult> _download(Transfer transfer) async {
  final input = jsonDecode(transfer.input) as Map<String, Object?>;
  final server = Uri.parse(input['server']! as String);
  final folder = Directory(input['folder']! as String);
  await folder.create(recursive: true);
  final log = File('${folder.path}/log');
  void write(String what) => log.writeAsStringSync(
    '${DateTime.now().millisecondsSinceEpoch} $what\n',
    mode: FileMode.append,
    flush: true,
  );

  File page(int number) => File('${folder.path}/$number.page');
  final missing = [
    for (var i = 0; i < pages; i++)
      if (!page(i).existsSync()) i,
  ];
  var done = pages - missing.length;
  write('start');
  await transfer.show(notice(done));

  String? pressed;
  final client = HttpClient()..connectionTimeout = const Duration(seconds: 10);
  // Breaks the requests that run.
  void end(String why) {
    write(why);
    client.close(force: true);
  }

  unawaited(transfer.stopped.then((reason) => end('stop-${reason.name}')));
  final presses = transfer.actions.listen((action) {
    if (pressed != null) return;
    pressed = action;
    end(action);
  });
  bool isOver() => pressed != null || transfer.isStopped;

  Future<void> work() async {
    while (missing.isNotEmpty && !isOver()) {
      final number = missing.removeAt(0);
      try {
        final request = await client.getUrl(server.resolve('/$number'));
        final response = await request.close();
        // Under another name until it is whole.
        final part = File('${page(number).path}.part');
        await response
            .timeout(const Duration(seconds: 20))
            .pipe(part.openWrite());
        await part.rename(page(number).path);
        done++;
        write('page');
        await transfer.show(notice(done));
      } on Exception {
        missing.add(number);
        if (isOver()) return;
        write('error');
        await Future<void>.delayed(const Duration(seconds: 2));
      }
    }
  }

  await Future.wait([for (var i = 0; i < _atOnce; i++) work()]);
  await presses.cancel();
  client.close();
  if (pressed == 'cancel') {
    await folder.delete(recursive: true);
    return const TransferResult.cancelled();
  }
  if (isOver()) return const TransferResult.paused();
  write('ready');
  return const TransferResult.finished(
    TransferNotice(title: 'A made-up book', text: 'Ready to read'),
  );
}
