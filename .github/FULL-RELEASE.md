# Preparing a Full update from either laptop

Open **Actions → Full APK release → Run workflow**. Leave **Use workflow from** on `main`. Enter the app branch you have reviewed. The suggested branch includes the Apps search and Selected filter. Choose main as the app branch only after it contains a newer version than the public APK.

1. Keep the signing box clear to test. Check the build summary for the source commit, old and new versions and unsigned APK hash.
2. To prepare a release, rerun **Run workflow** with the signing box ticked. Check the exact commit again before approving **full-signing**. A branch can move between runs.
3. Open **Releases**. Review the draft and notes, test the signed APK on a matching Full installation, then publish as a stable release when ready. Preview installations have a separate app identity.

Only the repository owner can run the jobs. There are no push or pull request triggers. The build job uses the read-only package token. A fresh job verifies the APK against the latest public Full release. The signing runner never checks out the project. It uses only the verified APK and pinned actions. Unsigned artifacts expire after one day. Signed output is attached only to the draft.

## One-time setup for the repository owner

In **Settings → Environments** create `full-signing`. Require the owner as a reviewer, allow approval of the owner's own runs, and restrict deployments to the branch `main` only. Restrict who can change the workflow. Review any proposed workflow change before approving a release.

On the original signing computer, verify the certificate SHA-256 against the published Full APK. The expected value is `e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af`. Keep an encrypted offline backup. Use a keystore containing only the Full key.

Use **environment secrets** in `full-signing`. Never place values in the workflow, repository, issue tracker, chat or command history.

| Secret | Value |
| --- | --- |
| `FULL_KEYSTORE_B64` | Single-line Base64 of the original keystore. Base64 is only an encoding. |
| `FULL_STORE_PASSWORD` | Keystore password |
| `FULL_KEY_ALIAS` | Alias of the matching private key |
| `FULL_KEY_PASSWORD` | Key password, even if identical to the store password |

An unrelated signing key cannot update installed Full APKs. If a check fails, inspect the failing step. Do not replace the expected fingerprint to force a different signer through. The workflow refuses an existing tag or release. Resume an existing draft from Releases.
