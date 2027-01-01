#!/usr/bin/env bash
# Checks the style of the Kotlin code and looks for common mistakes in it.
set -euo pipefail

tools=${RUNNER_TEMP:-$(mktemp --directory)}
fetch() {
  curl --fail --silent --show-error --location --retry 3 --output "$tools/$1" "https://github.com/$2"
  echo "$3  $tools/$1" | sha256sum --check
}
fetch ktlint.jar pinterest/ktlint/releases/download/1.8.0/ktlint \
  a3fd620207d5c40da6ca789b95e7f823c54e854b7fade7f613e91096a3706d75
fetch detekt.jar detekt/detekt/releases/download/v1.23.8/detekt-cli-1.23.8-all.jar \
  2ce2ff952e150baf28a29cda70a363b0340b3e81a55f43e51ec5edffc3d066c1

java -jar "$tools/ktlint.jar" 'android/src/**/*.kt' 'example/android/app/src/**/*.kt'
java -jar "$tools/detekt.jar" --build-upon-default-config --input android/src
