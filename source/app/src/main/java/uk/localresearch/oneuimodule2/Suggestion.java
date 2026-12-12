package uk.localresearch.oneuimodule2;

/** One rules- or model-produced suggestion. All fields stay on device. */
final class Suggestion {
    final String type;       // otp, calendar, parcel, call, navigate, reminder
    final String title;
    final String body;
    final String actionLabel;
    final String actionKind; // copy, calendar, view_url, dial, navigate, reminder
    final String actionData;
    final String sourcePkg;
    final String debounceKey;

    Suggestion(String type, String title, String body, String actionLabel,
               String actionKind, String actionData, String sourcePkg, String debounceKey) {
        this.type = type;
        this.title = title;
        this.body = body;
        this.actionLabel = actionLabel;
        this.actionKind = actionKind;
        this.actionData = actionData;
        this.sourcePkg = sourcePkg;
        this.debounceKey = debounceKey;
    }
}
