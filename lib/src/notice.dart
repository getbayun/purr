// SPDX-License-Identifier: Apache-2.0

part of '../purr.dart';

/// A button under the notification.
@immutable
class TransferAction {
  /// Creates a button. [id] comes back in [Transfer.actions].
  const new(this.id, this.label);

  /// Says which button it was.
  final String id;

  /// What a person sees.
  final String label;
}

/// What the notification shows.
@immutable
class TransferNotice {
  /// Creates the content of a notification.
  const new({
    required this.title,
    this.text = '',
    this.progress,
    this.actions = const [],
    this.link,
    this.android = const AndroidNotice(),
  }) : assert(
         progress == null || (progress >= 0 && progress <= 1),
         'progress is from 0 to 1',
       );

  /// The first line.
  final String title;

  /// The second line, such as "12 of 40 pages".
  final String text;

  /// From 0 to 1. Without it the bar moves, but shows no value.
  final double? progress;

  /// The buttons, where [TransferSupport.hasActions]. Android shows three at
  /// most.
  final List<TransferAction> actions;

  /// The place in the app that a tap opens, such as `/downloads`. Flutter hands
  /// it to the router of the app like any other deep link, also when the tap
  /// starts the app. Without it the app opens where it was.
  final Uri? link;

  /// What only Android has.
  final AndroidNotice android;

  String _toJson() => jsonEncode({
    'title': title,
    'text': text,
    'progress': progress,
    'link': '${link ?? ''}',
    'shortText': android.shortText,
    'icon': android.icon ?? '',
    'isLive': android.isLive,
    'actions': [
      for (final action in actions) {'id': action.id, 'label': action.label},
    ],
  });
}

/// The part of a [TransferNotice] that only Android has.
@immutable
class AndroidNotice {
  /// Creates the part for Android.
  const new({this.shortText, this.icon, this.isLive = true});

  /// For the status bar, when this is a Live Update. Shorter than 7 characters
  /// always fits.
  final String? shortText;

  /// The name of a drawable of the app, in one colour.
  final String? icon;

  /// Whether to ask for a Live Update. It is meant for something that a person
  /// started and wants to follow.
  final bool isLive;
}
