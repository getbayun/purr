// SPDX-License-Identifier: Apache-2.0

/// Runs one long transfer, on Android also when the app is closed, with one
/// notification that shows its progress.
library;

import 'dart:async';
import 'dart:convert';
import 'dart:ui';

import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';

part 'src/notice.dart';
part 'src/purr.dart';
part 'src/state.dart';
part 'src/transfer.dart';
