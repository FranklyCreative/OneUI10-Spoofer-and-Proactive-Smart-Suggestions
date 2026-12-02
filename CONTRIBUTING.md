# Contributing

Thanks for helping. This is a small hobby project, so the process is light.

AI coding agents should read [AGENTS.md](AGENTS.md) first.

1. Fork the repository and make your change on a branch.
2. Follow [BUILD.md](BUILD.md) to build and run `./test.sh`. All 109 checks must pass, and new logic should come with a check in `source/tests/ParseTest.java`.
3. If you change behaviour, update the README and its changelog.
4. Open a pull request that says what changed and which phone and One UI build you tested on. One UI 9.5 Beta 2 reports are especially welcome, as it is untested.

Rules of thumb:

- **Never commit signing keys, passwords, tokens, models, APKs or personal data** (serial numbers, account names, IP addresses, file paths). Use **Sam** in sample or test text, not a real name. Use your own key for your own builds.
- Keep the module free of network access and analytics.
- Keep scope tight. Spoofing must stay limited to the apps the user ticks, and never run in Settings, Galaxy Store or Samsung's account and payment apps.
- Keep pull requests small and focused.
- Contributions are licensed under the Apache License 2.0, the same as the project.

Bug reports are most useful with: phone model, One UI build, Vector or LSPosed version, and the module's `[OneUI10Spoof]` lines from the Vector logs.
