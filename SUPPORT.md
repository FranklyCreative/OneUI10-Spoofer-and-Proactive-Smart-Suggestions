# OneUi Pro banners and coffee support

## What ships

The default Full and Preview builds show a single **Galaxy reviews** row with a 48 dp minimum touch target at the end of Home. Its [FrankOneDigital destination](https://frankonedigital.com/reviews) opens externally after a tap. The page is never preloaded. This configuration contains neither AdMob nor UMP. The cup menu can hide or restore the link and still offers an optional tip. The three-day reminder respects the user’s own setting. Opening support options doesn’t opt the user out. An existing ad-free entitlement hides the link automatically. The local preview also supports a reversible supporter simulation.

| Gradle property | Development build | Release build |
| --- | --- | --- |
| ONEUI_AD_MODE=reviews or unset | Local reviews link | Local reviews link |
| ONEUI_AD_MODE=test | Google demo banner and ad-free trial | Local reviews link |
| ONEUI_AD_MODE=paid with complete publisher settings | Local reviews link | Verified supporter removal and live banner |
| Play in all cases | No promotional row or ad libraries | No promotional row or ad libraries |

In a test build the local link stays in place until you choose **Preview a Google test advert** from the cup menu. Turning this off restores the link. Only Google sample identifiers are used. The test build ignores any live verification origin. A demo tip is voluntary and never unlocks a paid entitlement. For local testing add `-PONEUI_AD_MODE=test` to the preview build. The default and test configuration use the same preview package, so only one can be installed at a time.

## Optional Google banners

Only the end of Home can show an ad. The slot uses the measured width after padding and stays empty unless a 320 × 50 dp banner fits, the window is at least 360 dp tall and the screen is visible. The filled banner has 24 dp space above and below. There are no floating, full-screen or interstitial ads. A failed request cannot hold space. The Google privacy form takes priority and a failed consent update prevents the ad request.

## Before enabling paid inventory

1. In AdMob, match the Android app to `uk.localresearch.oneuimodule2`, use one fixed banner unit for Home and configure the required privacy messages. Complete account and app review. [Google limits ad serving for apps outside supported stores](https://support.google.com/admob/answer/9989980?hl=en-GB). GitHub distribution alone does not assure approval or earnings.
2. Publish accurate audience, privacy, data retention and app-store disclosures before distribution. Review Google’s [Mobile Ads data disclosures](https://developers.google.com/admob/android/privacy/play-data-disclosure) and [UMP consent controls](https://developers.google.com/admob/android/privacy). Confirm regional requirements, age settings and any applicable store payment rules.
3. Provision the coffee verification service on a public HTTPS host. Verify a payment, replay, refund and manual restore in staging. Consult the verification service runbook for webhook registration. Keep payment secrets and database backups outside the app and the repository.
4. Only when ready, set ONEUI_AD_MODE=paid and inject `ONEUI_ADMOB_APP_ID`, `ONEUI_ADMOB_BANNER_ID` and `ONEUI_SUPPORT_ORIGIN` as environment variables or private Gradle properties. The origin must be a bare HTTPS hostname. Partial or demo publisher IDs are rejected for paid builds. Keep a separate app ID and unit for each app.
5. Build `:app:assembleFullRelease` in the Android Gradle project. Check the merged manifest, package, signing identity, permissions and store declarations before any distribution. Do not click live ads while testing.

## Verification and recovery

Open the coffee button. In a configured release, select **Remove ads with a coffee**. The app generates a private 128-bit code and copies a public reference starting with `UI-coffee-`. Paste just that reference into the coffee support message. A tip without the matching reference cannot be associated automatically. Return to the app and select **Check payment** if verification is delayed. Keep a copy of **Copy private restore code** somewhere private for reinstall or another device. A private code is a bearer credential. Do not post it or use it as the coffee message.

The app posts the private code only to the configured HTTPS verification service at `/v1/verify`. The service replies with `active`, `pending` or `refunded`. Returning from checkout triggers a check. A verified purchase survives offline use. The app rechecks when resumed after a day and only a confirmed refund revokes it. A public reference, a browser visit and the demo switch cannot grant a paid unlock. The other app requires its own coffee.

## Data handling and acceptance checks

- Non-personalised ads can still send IP address, device and app information, diagnostics, interactions and identifiers to Google. Advertising ID, topics and attribution permissions are removed. The app never supplies editor media, typed text, notifications, installed-app lists or root data to the banner. The cup menu includes data details and opens **Ad privacy options** whenever UMP requires it.
- Buy Me a Coffee processes checkout in a browser. The app does not collect card details or request an email for restoration. The verification service stores payment ID, public reference and refund state. TLS endpoints necessarily see the network address. Avoid logging bodies, IPs, codes and webhook headers. Set retention and deletion procedures before launch.
- Use [Google’s demo units](https://developers.google.com/admob/android/test-ads) in explicitly selected test builds. The banner should say **Test Ad**. Test denied consent, unavailable forms, offline startup, no fill, large text, a narrow cover screen, unfolded rotation, split window and short landscape. Check that the slot never overlaps a control or floating navigation. Test the demo switch twice and leave/reopen the screen.
- Confirm the default and Play classpaths have no Mobile Ads or UMP SDKs even if identifiers are present. Confirm a live unit never appears in debug or preview. Exercise verification and reversal with test fixtures in isolation before using real payments.
