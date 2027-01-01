// SPDX-License-Identifier: Apache-2.0

import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:material_ui/material_ui.dart';
import 'package:purr/purr.dart';
import 'package:purr_example/download.dart';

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
  var _status = '';

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(
      const Duration(milliseconds: 500),
      (_) => unawaited(_refresh()),
    );
  }

  @override
  void dispose() {
    _timer.cancel();
    _server.dispose();
    super.dispose();
  }

  Future<void> _refresh() async {
    final isRunning = await Purr.isRunning();
    final log = File('${_folder.path}/log');
    final lines = log.existsSync() ? log.readAsLinesSync() : const <String>[];
    final status = describe(lines, isRunning: isRunning);
    if (mounted && status != _status) setState(() => _status = status);
  }

  Future<void> _start() async {
    final result = await Purr.start(
      download,
      channelName: 'Downloads',
      notice: const TransferNotice(title: 'A made-up book'),
      input: jsonEncode({'server': _server.text, 'folder': _folder.path}),
    );
    if (!mounted) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(result.name)));
  }

  Future<void> _clear() async {
    await Purr.stop();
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
              const OutlinedButton(onPressed: Purr.stop, child: Text('Stop')),
              OutlinedButton(onPressed: _clear, child: const Text('Delete')),
            ],
          ),
          const SizedBox(height: 16),
          Text(_status),
        ],
      ),
    ),
  );
}

/// Sums up the [log] of a download.
String describe(List<String> log, {required bool isRunning}) {
  final events = [
    for (final line in log)
      if (line.split(' ') case [final time, final what])
        (time: int.parse(time), what: what),
  ];
  int count(String what) => events.where((event) => event.what == what).length;
  var longest = 0;
  for (var i = 1; i < events.length; i++) {
    final gap = events[i].time - events[i - 1].time;
    if (gap > longest) longest = gap;
  }
  final time = events.isEmpty ? 0 : events.last.time - events.first.time;
  return [
    if (isRunning) 'Runs' else 'Does not run',
    '${count('page')} of $pages pages in ${time / 1000} s',
    'Longest time without anything new: ${longest / 1000} s',
    'Starts: ${count('start')}',
    'Stops: ${count('stop')}',
    'Errors: ${count('error')}',
  ].join('\n');
}
