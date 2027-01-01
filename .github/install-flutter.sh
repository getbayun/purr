#!/usr/bin/env bash
# Installs Flutter on a runner.
set -euo pipefail

version=3.50.4
# From https://docs.flutter.dev/install/archive. Changes together with the version.
sha256=42e2c5ae1fb14b1653570b17d5f7b30d11cc3fb412d03e695ef8150bb8abf468
archive=flutter_linux_$version-stable.tar.xz

cd "$RUNNER_TEMP"
curl --fail --silent --show-error --location --retry 3 --remote-name \
  "https://storage.googleapis.com/flutter_infra_release/releases/stable/linux/$archive"
echo "$sha256  $archive" | sha256sum --check
tar --extract --no-same-owner --file "$archive"
rm "$archive"

echo "$RUNNER_TEMP/flutter/bin" >> "$GITHUB_PATH"
"$RUNNER_TEMP/flutter/bin/flutter" config --no-analytics
