// SPDX-License-Identifier: Apache-2.0

import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:material_ui/material_ui.dart';
import 'package:purr/purr.dart';
import 'package:purr_example/download.dart';

const _id = 'book';

void main() => runApp(const MaterialApp(title: 'purr', home: Example()));

/// The only screen.
class Example extends StatefulWidget {
  /// Creates the screen.
  const new({super.key});

  @override
  State<Example> createState() => _ExampleState();
}

class _ExampleState extends State<Example> {
  final _server = TextEditingController(text: 'http://127.0.0.1:8080');
  final _folder = Directory('${Directory.systemTemp.path}/book');
  late final Timer _timer;
  late final StreamSubscription<TransferState> _states;
  TransferState? _state;
  var _status = '';

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(
      const Duration(milliseconds: 500),
      (_) => _refresh(),
    );
    _states = Purr.states.listen((state) => setState(() => _state = state));
  }

  @override
  void dispose() {
    _timer.cancel();
    unawaited(_states.cancel());
    _server.dispose();
    super.dispose();
  }

  void _refresh() {
    final log = File('${_folder.path}/log');
    final lines = log.existsSync() ? log.readAsLinesSync() : const <String>[];
    final status = describe(lines);
    if (status != _status) setState(() => _status = status);
  }

  Future<void> _start() async {
    final result = await Purr.start(
      download,
      id: _id,
      android: const AndroidOptions(channelName: 'Downloads'),
      notice: const TransferNotice(title: 'A made-up book'),
      input: jsonEncode({'server': _server.text, 'folder': _folder.path}),
    );
    if (!mounted) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(result.name)));
  }

  Future<void> _clear() async {
    await Purr.stop(_id);
    if (_folder.existsSync()) await _folder.delete(recursive: true);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('purr')),
    body: SafeArea(
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          TextField(
            controller: _server,
            keyboardType: TextInputType.url,
            decoration: const InputDecoration(labelText: 'Server'),
          ),
          const SizedBox(height: 16),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              FilledButton(onPressed: _start, child: const Text('Download')),
              OutlinedButton(
                onPressed: () => Purr.stop(_id),
                child: const Text('Stop'),
              ),
              OutlinedButton(onPressed: _clear, child: const Text('Delete')),
            ],
          ),
          const SizedBox(height: 16),
          LinearProgressIndicator(value: _state?.progress ?? 0),
          const SizedBox(height: 16),
          Text('State: ${_state ?? 'none'}'),
          Text(_status),
        ],
      ),
    ),
  );
}

/// Sums up the [log] of a download.
String describe(List<String> log) {
  final events = [
    for (final line in log)
      if (line.split(' ') case [final time, final what])
        (time: int.parse(time), what: what),
  ];
  int count(String what) =>
      events.where((event) => event.what.startsWith(what)).length;
  var longest = 0;
  for (var i = 1; i < events.length; i++) {
    final gap = events[i].time - events[i - 1].time;
    if (gap > longest) longest = gap;
  }
  final time = events.isEmpty ? 0 : events.last.time - events.first.time;
  return [
    '${count('page')} of $pages pages in ${time / 1000} s',
    'Longest time without anything new: ${longest / 1000} s',
    'Starts: ${count('start')}',
    'Stops: ${count('stop')}',
    'Errors: ${count('error')}',
  ].join('\n');
}
