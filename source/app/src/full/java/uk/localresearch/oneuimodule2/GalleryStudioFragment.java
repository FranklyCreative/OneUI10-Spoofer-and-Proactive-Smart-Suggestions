package uk.localresearch.oneuimodule2;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Explicit alternatives when Samsung's editor cannot create a clip. */
public final class GalleryStudioFragment extends BaseSeslPrefsFragment {
    private MediaJob job;
    private final ActivityResultLauncher<String[]> slides = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), this::confirmShort);
    private final ActivityResultLauncher<String[]> assisted = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), photos -> confirmShort(photos,true));
    private final ActivityResultLauncher<String[]> source = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || !"content".equals(uri.getScheme())) return;
                job.reference = uri;
                reloadScreen();
            });

    @Override public void onCreatePreferences(Bundle saved, String key) {
        job = new ViewModelProvider(requireActivity()).get(MediaJob.class);
        super.onCreatePreferences(saved,key);
    }

    @Override public void onViewCreated(@NonNull View view, Bundle saved) {
        super.onViewCreated(view,saved);
        job.messages.observe(getViewLifecycleOwner(), ignored -> reloadScreen());
    }

    @Override protected void buildPreferences(@NonNull PreferenceScreen screen) {
        SettingsHost h = host();
        if (h == null) return;
        String message = job.messages.getValue();
        if (message != null) {
            PreferenceCategory result = addCategory(screen,job.busy ? "Working" : "Result");
            Uri saved = job.saved;
            if (saved == null) addActionPref(result,message,null,null,null);
            else addNavigationPref(result,R.drawable.ic_oui_image_outline,"Play video",message,null,() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(saved,"video/mp4")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                } catch (RuntimeException missing) { h.showToast("Open Gallery → OneUi Pro."); }
            });
        }
        if (job.busy) return;
        PreferenceCategory offline = addCategory(screen,"Shorts");
        addActionPref(offline,R.drawable.ic_oui_image_outline,"Create from photos",
                "Choose 5–30 photos for a silent vertical slideshow. Two seconds per photo with fades. Runs on this device.",
                null, () -> slides.launch(new String[]{"image/*"}));

        boolean key = CollectionsKeyStore.hasApiKey(requireContext(),"gemini");
        if (key) addActionPref(offline,R.drawable.ic_oui_star_outline,"Arrange with Gemini",
                "Gemini Flash chooses the order. OneUi Pro makes the video on your phone. Review before sending previews.",
                null, () -> assisted.launch(new String[]{"image/*"}));
        else addActionPref(offline,"Arrange with Gemini","Save a Gemini key below to enable AI sequencing.",null,null);
        PreferenceCategory cloud = addCategory(screen,"Gen video with Gemini");
        addNavigationPref(cloud,R.drawable.ic_oui_security_outline,"Gemini API key",
                key ? "Saved on this device. Google’s video access and charges are separate."
                        : "Choose Gemini on the provider page, then add your key. A paid project may be required.",
                null, () -> h.navigateToSubPage(new MyCollectionsAiFragment(),"AI provider","Gemini settings"));
        if (!key) return;
        VideoEngine.PendingJob pending = StudioMedia.loadPendingJob(requireContext());
        if (pending != null && pending.hasWork()) {
            addActionPref(cloud, R.drawable.ic_oui_sync, "Check pending video",
                    "Fetch the in-progress video from Google without sending a new request.",
                    null, () -> {
                        if (!isResumed() || isHidden() || job.busy) return;
                        MediaJob work = job;
                        work.start(AiTimeline.Kind.STATUS,"Checking pending video with Google\u2026",
                                "Status check failed. No new request was sent.", app -> {
                            File out = File.createTempFile("gen-", ".mp4", app.getCacheDir());
                            try {
                                VideoEngine.RunResult res = StudioMedia.resumePendingAndPublish(app, out);
                                work.saved = res.ok && res.savedUri != null ? Uri.parse(res.savedUri) : null;
                                return res.userMessage;
                            } finally { out.delete(); }
                        });
                    });
            addActionPref(cloud, "Dismiss pending job",
                    "Remove the saved link from this phone. This won’t cancel a request at Google.",
                    null, () -> {
                        if (!isResumed() || isHidden() || job.busy) return;
                        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(requireContext())
                                .setTitle("Stop tracking this video?")
                                .setMessage("You won’t be able to retrieve this video here. Google may still finish the request and charge your API project.")
                                .setNegativeButton("Keep tracking", null)
                                .setPositiveButton("Dismiss", (dialog, which) -> {
                                    if (!isResumed() || isHidden() || job.busy) return;
                                    StudioMedia.clearPendingJob(requireContext());
                                    job.messages.setValue(null);
                                }));
                    });
            return;
        }
        addActionPref(cloud,job.reference == null ? "Add a reference photo" : "Replace reference photo",
                job.reference == null ? "Optional. You can also create a video from just a description."
                        : "One photo selected for this request. Nothing has been uploaded.",
                null, () -> source.launch(new String[]{"image/*"}));
        if (job.reference != null) addActionPref(cloud,"Remove photo",null,null,() -> {
            job.reference = null;
            reloadScreen();
        });
        addSwitchPref(cloud,"Vertical video","9:16 when on, 16:9 when off",job.portrait,true, value -> job.portrait=value);
        addActionPref(cloud,R.drawable.ic_oui_star_outline,"Describe your video",
                "Five seconds with Gemini Omni Flash. Review the request before sending.",null,this::ask);
    }

    private void confirmShort(List<Uri> selected) { confirmShort(selected,false); }

    private void confirmShort(List<Uri> selected, boolean gemini) {
        if (selected == null || selected.isEmpty()) return;
        if (!ShortFrames.validCount(selected.size()) || selected.stream().anyMatch(u -> !"content".equals(u.getScheme()))) {
            job.messages.setValue("Choose 5–30 photos. Nothing was saved.");
            return;
        }
        List<Uri> photos = new ArrayList<>(selected);
        AlertDialog confirm = new AlertDialog.Builder(requireContext())
                .setTitle("Create a " + photos.size()*2 + "-second Short?")
                .setMessage(gemini ? "Send " + photos.size() + " JPEG previews (up to 256 px each) to Google Gemini Flash for sequencing? Your API project may be charged. OneUi Pro exports the MP4 locally using all selected photos." : photos.size() + " photos in the order returned by the picker. Saves a 720 × 1280 MP4 to Gallery.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton(gemini ? "Send and create" : "Create",(d,w) -> {
                    if (!isResumed() || isHidden() || job.busy) return;
                    MediaJob work = job;
                    work.start(gemini ? AiTimeline.Kind.SHORT : null,gemini ? "Gemini is arranging your Short… Keep this page open." : "Making your Short… Keep this page open.",
                            "Could not export the Short. Check storage and try five local JPEGs.",app -> {
                        File out = File.createTempFile("slides-", ".mp4", app.getCacheDir());
                        try {
                            List<Uri> sequence = photos;
                            if (gemini) {
                                try { sequence = ShortPlanner.plan(app,photos); }
                                catch (ShortPlanner.ProviderError error) {
                                    return "Gemini returned HTTP " + error.status + ". Check key, model access and quota or use Create from photos offline.";
                                } catch (Exception failed) {
                                    return "No usable Gemini sequence. Check usage before retrying or use Create from photos offline.";
                                }
                            }
                            OfflineShort.encode(app,sequence,out);
                            work.saved = StudioMedia.publish(app,out,"Short",true);
                            return (gemini ? "Gemini arranged the photos. " : "") + "OneUi Pro saved the Short in Gallery → OneUi Pro.";
                        } finally { out.delete(); }
                    });
                }).create();
        confirm.show();
        SeslGlassHelper.styleDialog(confirm);
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }

    private void ask() {
        Uri uri = job.reference;
        boolean portrait = job.portrait;
        EditText input = new androidx.appcompat.widget.AppCompatEditText(requireContext());
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setMinLines(2);
        input.setMaxLines(5);
        input.setHint("Describe the movement and scene");
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(VideoRequest.MAX_PROMPT)});
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Generate a 5-second video?")
                .setMessage("Google will receive your description" + (uri == null ? "" : " and the selected photo")
                        + " for " + (portrait ? "vertical" : "landscape")
                        + " video (5 s, Gemini Omni Flash, paid API tier required). Your project may be charged. Leaving this page keeps tracking the active request.")
                .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Send to Google",null).create();
        if (dialog.getWindow() != null) dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.show();
        SeslGlassHelper.styleDialog(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String prompt = input.getText().toString().trim();
            if (prompt.isEmpty()) { input.setError("Enter a description"); return; }
            if (!isResumed() || isHidden() || job.busy) return;
            dialog.dismiss();
            MediaJob work = job;
            work.reference = null;
            work.start(AiTimeline.Kind.VIDEO,"Generating with Google\u2026 You can leave this page while it runs.",
                    "Video generation failed. Check Google\u2019s usage and device storage before trying again.",app -> {
                String image;
                try { image = StudioMedia.jpeg(app,uri); }
                catch (Exception unreadable) { return "Choose another photo. Nothing was sent."; }
                File out = File.createTempFile("gen-", ".mp4", app.getCacheDir());
                try {
                    VideoEngine.RunResult res = StudioMedia.generateAndPublish(app,prompt,image,portrait,out);
                    work.saved = res.ok && res.savedUri != null ? Uri.parse(res.savedUri) : null;
                    return res.userMessage;
                } finally { out.delete(); }
            });
        });
    }
}
