// SPDX-License-Identifier: Apache-2.0

import 'dart:io';
import 'dart:math';
import 'dart:typed_data';

/// Sends 1 MB for every address. The first argument is a delay in
/// milliseconds, to make the download longer.
Future<void> main(List<String> arguments) async {
  final delay = Duration(milliseconds: int.parse(arguments.firstOrNull ?? '0'));
  final random = Random();
  final page = Uint8List.fromList([
    for (var i = 0; i < 1000000; i++) random.nextInt(256),
  ]);
  final server = await HttpServer.bind(InternetAddress.anyIPv4, 8080);
  stdout.writeln('http://<address of this computer>:8080');
  await for (final request in server) {
    Future<void>.delayed(delay, () async {
      request.response
        ..contentLength = page.length
        ..add(page);
      await request.response.close();
    }).ignore();
  }
}
