# Third-party licences

The module is Apache 2.0 (see the `LICENSE` file at the top of the repository). It builds against, and its APK bundles, the following third-party code. None of the binaries are stored in this repository: `source/fetch-tools.sh` downloads them from Google Maven and Maven Central and checks each against a pinned SHA-256.

| Component | Version | Licence | Notes |
| --- | --- | --- | --- |
| Shizuku API and provider (Full only) | 13.1.5 | MIT | [Shizuku-API-LICENSE.txt](Shizuku-API-LICENSE.txt) |
| LiteRT-LM (`litertlm-android`) | 0.20.0 | Apache 2.0 | `LiteRT-LM-LICENSE.txt`, `LiteRT-LM-THIRD_PARTY_NOTICE.txt` |
| LiteRT and LiteRT GPU accelerator | 2.4.0 | Apache 2.0 | `LiteRT-LICENSE.txt`, `LiteRT-THIRD_PARTY_NOTICE.txt` (the same notice file ships in both artefacts) |
| Kotlin standard library and reflection | 2.4.0 | Apache 2.0 | https://github.com/JetBrains/kotlin |
| kotlinx.coroutines | 1.11.0 | Apache 2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| JetBrains annotations | 23.0.0 | Apache 2.0 | https://github.com/JetBrains/java-annotations |
| Gson | 2.14.0 | Apache 2.0 | https://github.com/google/gson |
| Xposed API (`api-82.jar`, compile-time only, not bundled in the APK) | 82 | Apache 2.0 | https://github.com/rovo89/XposedBridge |
| org.json (tests only) | 20250517 | JSON licence | Downloaded by `fetch-tools.sh`, not distributed |

The Gemma 4 model is a separate download from Hugging Face and is not part of this repository or the APK. Check the licence on its model page before use.
