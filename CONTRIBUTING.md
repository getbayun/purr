# Contributing to purr

Ideas, bug reports and code are welcome. Everyone who takes part follows the [code of conduct](CODE_OF_CONDUCT.md).

## Before you write code

Open an issue first, unless the change is small. purr stays small on purpose: it shows notifications, and the app decides about everything else. Nothing here may depend on Bayun or on one downloader.

We don't write ADRs here. When a decision needs a reason, a sentence or two in the README is enough.

## Code from other projects

You may read other libraries. If you take a piece of code, its license has to allow it in an Apache 2.0 project. Keep its copyright notice and say in the pull request where it comes from.

The same goes for AI tools. You are responsible for what you submit.

## Checks

```sh
flutter pub get
dart format .
flutter analyze
flutter test
.github/lint-kotlin.sh
```

CI treats warnings as errors. It also runs Android Lint, [typos](https://github.com/crate-ci/typos) (spelling) and [zizmor](https://github.com/zizmorcore/zizmor) (workflow security). `lint-kotlin.sh` runs [ktlint](https://github.com/pinterest/ktlint) and [detekt](https://github.com/detekt/detekt). The Kotlin code has no tests yet, so try changes of it on a device.

Every bug fix comes with a test that fails without it. Say in the pull request on which device and version of Android you tried the change.

## Language and license

Code, comments, commits, issues and pull requests are in English. Plain English is best, and it doesn't have to be perfect.

Your contribution is licensed under [Apache 2.0](LICENSE). There is no contributor license agreement. New source files start with `// SPDX-License-Identifier: Apache-2.0`.
