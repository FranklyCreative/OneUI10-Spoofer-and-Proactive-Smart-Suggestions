package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;
import java.io.File;

/** Single-photo share target. No automatic generation, caller prompts or results to the sender. */
public final class GalleryGeminiActivity extends AppCompatActivity {
    private Panel panel;
    private MediaJob job;
    private LinearLayout column;
    private TextView status;
    private AppCompatButton send, close, photo, video;
    private AppCompatEditText prompt;
    private ImageView preview;
    private int ink, muted, surface;

    public static final class Panel extends AndroidViewModel {
        final MutableLiveData<Boolean> ready = new MutableLiveData<>();
        volatile Bitmap bitmap;
        boolean loaded, movie;
        String text = "";
        public Panel(Application app) { super(app); }
        void load(Uri uri) {
            loaded=true;
            new Thread(() -> {
                try {
                    bitmap=StudioMedia.photo(getApplication(),uri);
                    ready.postValue(true);
                } catch(Exception badPhoto) { ready.postValue(false); }
            },"gallery-preview").start();
        }
    }

    static Uri selected(Intent intent) {
        try {
            if (intent==null || !Intent.ACTION_SEND.equals(intent.getAction())
                    || intent.getType()==null || !intent.getType().startsWith("image/")
                    || (intent.getClipData()!=null && intent.getClipData().getItemCount()!=1)) return null;
            Uri source=androidx.core.content.IntentCompat.getParcelableExtra(intent,Intent.EXTRA_STREAM,Uri.class);
            if (source==null && intent.getClipData()!=null) source=intent.getClipData().getItemAt(0).getUri();
            if (source==null || !"content".equals(source.getScheme()) || source.getAuthority()==null
                    || source.getAuthority().isEmpty() || source.getUserInfo()!=null) return null;
            return source;
        } catch(RuntimeException malformed) { return null; }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setFinishOnTouchOutside(false);
        panel=new ViewModelProvider(this).get(Panel.class);
        job=new ViewModelProvider(this).get(MediaJob.class);
        Uri source=selected(getIntent());
        setIntent(new Intent());
        boolean dark=(getResources().getConfiguration().uiMode & 48)==32;
        surface=dark?0xff222225:0xfffafafa;
        ink=getColor(R.color.oneui_text_primary);
        muted=getColor(R.color.oneui_text_secondary);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(round(surface,28));
        column=new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(22),dp(20),dp(22),dp(16));
        scroll.addView(column);
        setContentView(scroll);
        getWindow().setLayout(Math.min(dp(480),getResources().getDisplayMetrics().widthPixels-dp(28)),
                WindowManager.LayoutParams.WRAP_CONTENT);
        getWindow().setGravity(getResources().getConfiguration().screenWidthDp>=600 ? Gravity.CENTER : Gravity.BOTTOM);
        TextView title=label("Create with Gemini",23,ink);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_oui_star_outline,0,0,0);
        title.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(ink));
        title.setCompoundDrawablePadding(dp(9));
        preview=new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setContentDescription(getString(R.string.ui_your_selected_photo));
        preview.setPadding(0,dp(9),0,dp(9));
        column.addView(preview,-1,dp(getResources().getConfiguration().screenHeightDp<560 ? 94 : 152));
        LinearLayout tabs=row();
        photo=button(tabs,getString(R.string.ui_edit_photo));
        video=button(tabs,getString(R.string.ui_make_video));
        photo.setOnClickListener(v -> choose(false));
        video.setOnClickListener(v -> choose(true));
        prompt=new AppCompatEditText(this);
        prompt.setMinLines(2);
        prompt.setMaxLines(5);
        prompt.setTextSize(16);
        prompt.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        prompt.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        prompt.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        prompt.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);
        prompt.setFilters(new InputFilter[]{new InputFilter.LengthFilter(VideoRequest.MAX_PROMPT)});
        prompt.setSaveEnabled(false);
        prompt.setText(panel.text);
        column.addView(prompt);
        status=label("Opening photo…",14,muted);
        status.setPadding(0,dp(8),0,dp(12));
        LinearLayout actions=row();
        close=button(actions,getString(R.string.ui_cancel));
        close.setOnClickListener(v -> finish());
        send=button(actions,getString(R.string.ui_create));
        send.setBackground(round(ink,26));
        send.setTextColor(surface);
        send.setEnabled(false);
        send.setOnClickListener(v -> submit());
        job.messages.observe(this,message -> {
            if(message==null) return;
            tabs.setVisibility(View.GONE);
            prompt.setVisibility(View.GONE);
            status.setText(message);
            close.setText(getString(R.string.ui_common_coffee_close));
            close.setEnabled(!job.busy);
            send.setVisibility(job.saved==null ? View.GONE : View.VISIBLE);
            send.setEnabled(!job.busy);
            send.setText(getString(R.string.ui_view_result));
            send.setOnClickListener(v -> openResult());
        });
        panel.ready.observe(this,ready -> {
            if(job.messages.getValue()!=null) {
                if(panel.bitmap!=null) preview.setImageBitmap(panel.bitmap);
                return;
            }
            if(!ready) { job.messages.setValue("Share one readable photo from Gallery."); return; }
            preview.setImageBitmap(panel.bitmap);
            choose(panel.movie);
        });
        if(!panel.loaded) {
            if(source==null || state!=null) {
                job.messages.setValue("Return to Gallery and share one photo to start.");
            } else if(!CollectionsKeyStore.hasApiKey(this,"gemini")) {
                job.messages.setValue("In OneUi Pro, open Apps → My Collection, choose Gemini and add your API key. Then share this photo again.");
            } else panel.load(source);
        }
    }

    private void choose(boolean movie) {
        if(job.busy || job.messages.getValue()!=null || panel.bitmap==null) return;
        panel.movie=movie;
        photo.setSelected(!movie);
        video.setSelected(movie);
        for(AppCompatButton b:new AppCompatButton[]{photo,video}){
            b.setBackground(round(b.isSelected()?ink:surface,26));
            b.setTextColor(b.isSelected()?surface:ink);
        }
        prompt.setHint(movie?getString(R.string.ui_describe_the_movement):getString(R.string.ui_what_would_you_like_to_change));
        boolean pending=movie && StudioMedia.loadPendingJob(this)!=null;
        status.setText(pending?getString(R.string.ui_a_video_is_pending_check_it_in)
                : (movie?"Gemini Omni Flash · 5 seconds":"Gemini 2.5 Flash Image")
                + "\nGoogle receives this photo and your prompt. API charges may apply. Saves a new copy in Gallery.");
        send.setText(movie?getString(R.string.ui_create_video):getString(R.string.ui_edit_photo));
        send.setEnabled(!pending);
    }

    private void submit() {
        if(job.busy || job.messages.getValue()!=null || panel.bitmap==null || !hasWindowFocus()) return;
        String text=prompt.getText().toString().trim();
        if(!GalleryImage.validPrompt(text)) { prompt.setError(getString(R.string.ui_enter_a_description_without_any_api_key)); return; }
        boolean movie=panel.movie;
        MediaJob work=job;
        Bitmap input=panel.bitmap;
        prompt.clearFocus();
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(prompt.getWindowToken(),0);
        work.start(movie?"Creating your video… Keep this window open.":"Editing your photo… Keep this window open.",
                "Couldn’t finish. Check your Google usage and phone storage before trying again.",app -> {
                    java.io.ByteArrayOutputStream data=new java.io.ByteArrayOutputStream();
                    if(!input.compress(Bitmap.CompressFormat.JPEG,88,data)) return "Couldn’t prepare the photo. Nothing was sent.";
                    String jpeg=android.util.Base64.encodeToString(data.toByteArray(),android.util.Base64.NO_WRAP);
                    if(!movie) {
                        try { work.saved=StudioMedia.editPhoto(app,text,jpeg); }
                        catch(StudioMedia.EditFailure issue) { return issue.getMessage(); }
                        return "Photo saved in Gallery → OneUi Pro. Your original is unchanged.";
                    }
                    File output=File.createTempFile("gemini-video-", ".mp4", app.getCacheDir());
                    try {
                        VideoEngine.RunResult result=StudioMedia.generateAndPublish(app,text,jpeg,
                                input.getHeight()>input.getWidth(),output);
                        if(result.ok && result.savedUri!=null) work.saved=Uri.parse(result.savedUri);
                        return result.userMessage;
                    } finally { output.delete(); }
                });
    }

    private void openResult() {
        if(job.saved==null) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(job.saved,panel.movie?"video/mp4":"image/webp")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            finish();
        } catch(RuntimeException missing) { status.setText(getString(R.string.ui_open_gallery_oneui_pro_to_view_your)); }
    }

    @Override protected void onPause() {
        if(prompt!=null && job.messages.getValue()==null) panel.text=prompt.getText().toString();
        super.onPause();
    }

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable round(int c,int r) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(c);bg.setCornerRadius(dp(r));return bg;
    }
    private TextView label(String text,int size,int color) {
        TextView v=new AppCompatTextView(this);
        v.setTextSize(size); v.setTextColor(color); v.setText(text);
        column.addView(v,-1,-2);return v;
    }
    private LinearLayout row() {
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);column.addView(l,-1,-2);return l;
    }
    private AppCompatButton button(LinearLayout row,String text) {
        AppCompatButton b=new AppCompatButton(this);
        b.setAllCaps(false);b.setTextSize(15);b.setMinHeight(dp(48));
        b.setGravity(Gravity.CENTER);b.setText(text);b.setTextColor(ink);
        b.setPadding(dp(6),dp(6),dp(6),dp(6));
        b.setFilterTouchesWhenObscured(true);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);
        params.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,params);return b;
    }
}