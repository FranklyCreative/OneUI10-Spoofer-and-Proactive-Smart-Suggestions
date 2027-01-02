package uk.localresearch.oneuimodule2;
import java.util.List;
public class ParseTest {
  static int fails = 0;
  static void check(String name, boolean ok){ System.out.println((ok?"PASS ":"FAIL ")+name); if(!ok) fails++; }
  static int countToken(String haystack, String token){
    if (haystack == null || token == null || token.isEmpty()) return 0;
    int n = 0, from = 0;
    while (true) {
      int i = haystack.indexOf(token, from);
      if (i < 0) return n;
      n++;
      from = i + token.length();
    }
  }
  static void testCreationTools() throws Exception {
    final int v=WhatsNew.NOTES_VERSION;
    check("Feature tour appears on fresh install and upgrade", WhatsNew.Policy.shouldShow(v,0,100,100)
        && WhatsNew.Policy.shouldShow(v,v-1,100,200));
    check("Patch versions and downgrades never repeat a completed feature tour",
        !WhatsNew.Policy.shouldShow(v,v,100,200) && !WhatsNew.Policy.shouldShow(v+1,v,100,300)
        && !WhatsNew.Policy.shouldShow(v,v+1,100,200) && !WhatsNew.Policy.shouldShow(v-1,0,100,200));
    check("Invalid install times stay quiet",!WhatsNew.Policy.shouldShow(v,0,0,100)
        && !WhatsNew.Policy.shouldShow(v,0,300,200));
    SnowDrift drift = new SnowDrift();
    drift.fit(240f);
    drift.deposit(.5f, 1f);
    float firstLayer = drift.surface(.5f);
    drift.deposit(.5f, 1f);
    check("Snow piles up at the landing site with sloping sides",
        firstLayer > 0 && drift.surface(.5f) > firstLayer && drift.surface(.49f) > 0
        && drift.surface(.49f) < drift.surface(.5f) && drift.surface(.2f) == 0);
    for (int i = 0; i < 1000; i++) drift.deposit(i % 2 == 0 ? .5f : 0f, 1.3f);
    drift.fit(240f);
    check("Snow survives a layout scan and stays below the height limit",
        !drift.isEmpty() && drift.surface(.5f) > firstLayer && drift.surface(.5f) <= SnowDrift.MAX_HEIGHT
        && SnowDrift.MAX_HEIGHT == 18f && drift.surface(0) == 0 && drift.surface(1) == 0);
    // Avalanche angle-of-repose relaxation spreads steep central pileup outward naturally.
    check("Snow avalanche relaxation spreads steep crests into curved shoulders",
        drift.surface(.45f) > 0f && drift.surface(.55f) > 0f);
    float beforeCarve = drift.surface(.5f);
    float kickedVolume = drift.disturb(.5f, 18f, 0.7f);
    boolean allNonNegative = true;
    for (int s = 0; s <= drift.segments(); s++) {
        if (drift.height(s) < 0f) { allNonNegative = false; break; }
    }
    check("Snow drift disturb carves a hollow, returns kicked powder volume, and stays non-negative",
        kickedVolume > 0f && drift.surface(.5f) < beforeCarve && allNonNegative
        && new SnowDrift().disturb(.5f, 18f, 0.7f) == 0f);
    SnowDrift floorDrift = new SnowDrift(SnowDrift.FLOOR_MAX_HEIGHT);
    floorDrift.fit(412f);
    for (int i = 0; i < 600; i++) floorDrift.deposit(.5f, 1.3f);
    check("Floor snowbank supports deeper accumulation up to FLOOR_MAX_HEIGHT",
        SnowDrift.FLOOR_MAX_HEIGHT == 26f && floorDrift.surface(.5f) > SnowDrift.MAX_HEIGHT
        && floorDrift.surface(.5f) <= SnowDrift.FLOOR_MAX_HEIGHT);
    drift.fit(120f);
    check("Snow resets when a control changes size", drift.isEmpty() && drift.surface(.5f) == 0);
    drift.deposit(.25f, 1f);
    drift.clear();
    check("Removing a control clears its snow", drift.isEmpty() && drift.surface(.25f) == 0);
    check("Moderate launch density, with low memory and wide window limits",
        SnowField.flakeCount(384, false) == 461 && SnowField.flakeCount(384, true) == 230
        && SnowField.flakeCount(0, false) == 460 && SnowField.flakeCount(1440, false) == 700);
    check("Snow becomes light after ten seconds and does not ramp back up on a late touch",
        SnowField.visibleCount(460, 9999, SnowField.LIFE_MS) == 460
        && SnowField.visibleCount(460, 12000, SnowField.LIFE_MS) == 115
        && SnowField.extend(SnowField.LIFE_MS, 30000) == SnowField.LIFE_MS);
    check("Snow button is a toolbar action with narrow screen and large text fallback",
        WindowPolicy.snowAction(384, 1f, false) && !WindowPolicy.snowAction(320, 1f, false)
        && !WindowPolicy.snowAction(384, 1.5f, false) && !WindowPolicy.snowAction(384, 1f, true));
    String decSnowSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/DecemberSnow.java"));
    String settingsActSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/SettingsActivity.java"));
    String previewGlow = settingsActSrc.substring(settingsActSrc.indexOf("public void previewEdgeGlow()"),
        settingsActSrc.indexOf("public void refreshAllState()", settingsActSrc.indexOf("public void previewEdgeGlow()")));
    check("Manual glow previews explain power saving or reduced motion before any animation or haptic",
        previewGlow.contains("OneUiSparkleView.isReduceMotion(this)")
        && previewGlow.contains("R.string.ui_glow_power") && previewGlow.contains("R.string.ui_glow_motion")
        && previewGlow.contains("return;") && previewGlow.indexOf("return;") < previewGlow.indexOf("aiGlow.pulse(")
        && previewGlow.indexOf("return;") < previewGlow.indexOf("OneUiHaptics.play("));
    check("December snow runs continuously with batched drawPoints and non-consuming touch forwarding",
        !decSnowSrc.contains("DURATION_MS")
        && decSnowSrc.contains("canvas.drawPoints(")
        && decSnowSrc.contains("Paint.Cap.ROUND")
        && !decSnowSrc.contains("drawPath(") && !decSnowSrc.contains("placeOff(")
        && decSnowSrc.contains("field.moving(i)")
        && settingsActSrc.contains("DecemberSnow.onTouch(this, ev)"));
    check("Snow returns on reopen and process restore, but not rotation",
        DecemberSnow.freshStart(false, false) && DecemberSnow.freshStart(true, false)
        && DecemberSnow.freshStart(false, true) && !DecemberSnow.freshStart(true, true));
    check("Snow honours the December switch and motion preferences",
        DecemberSnow.eligible(11, true, true) && !DecemberSnow.eligible(11, false, true)
        && !DecemberSnow.eligible(11, true, false) && !DecemberSnow.eligible(0, true, true));
    check("Fireworks only for the seven local dates around New Year 2027",
        !NewYearFireworks.inWeek(java.time.LocalDate.of(2026, 12, 30))
        && NewYearFireworks.inWeek(java.time.LocalDate.of(2026, 12, 31))
        && NewYearFireworks.inWeek(java.time.LocalDate.of(2027, 1, 6))
        && !NewYearFireworks.inWeek(java.time.LocalDate.of(2027, 1, 7))
        && !NewYearFireworks.inWeek(java.time.LocalDate.of(2027, 12, 31)));
    check("Christmas title only through Boxing Day 2026",
        HolidayTitle.visible(2026,11,26) && !HolidayTitle.visible(2026,11,27)
        && !HolidayTitle.visible(2027,11,25) && !HolidayTitle.visible(2026,10,25));
    var brief = BriefDigest.sample();
    check("Brief highlights questions, times and deadlines",
        brief.size()==2 && brief.stream().anyMatch(t -> BriefDigest.WA.equals(t.pkg) && t.summary().contains("5:30"))
        && brief.stream().anyMatch(t -> BriefDigest.TG.equals(t.pkg) && t.summary().contains("Friday")));
    var safety = new BriefDigest.ThreadSummary("chat","Sam");
    for(String item : List.of("Verification code 923813", "PIN 2749", "Content hidden",
           "See you tomorrow", "See you tomorrow")) safety.accept(item,"",1);
    check("Brief omits hidden text, codes and repeats",
        safety.count()==1 && safety.summary().equals("See you tomorrow"));

    check("Gallery photo requests go to the image model", VideoRequest.shouldSendApiKey(GalleryImage.URL)
        && GalleryImage.URL.endsWith("/gemini-2.5-flash-image:generateContent"));
    var imageBody=GalleryImage.request("Blue roof","dGVzdA==");
    check("Gallery sends exactly one reference and asks for one image",
        imageBody.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").length()==2
        && imageBody.getJSONObject("generationConfig").getInt("candidateCount")==1
        && !imageBody.has("key"));
    check("Gallery rejects blank prompts and pasted keys", !GalleryImage.validPrompt("   ")
        && !GalleryImage.validPrompt("edit this AQ."+"x".repeat(38)));
    var pic = new org.json.JSONObject().put("inlineData",new org.json.JSONObject().put("mimeType","image/png").put("data","dGVzdA=="));
    var candidate = new org.json.JSONObject().put("content",new org.json.JSONObject().put("parts",
        new org.json.JSONArray().put(new org.json.JSONObject().put("text","reply")).put(pic)));
    var galleryReply = new org.json.JSONObject().put("candidates",new org.json.JSONArray().put(candidate));
    check("Gallery selects image parts after text", "test".equals(new String(GalleryImage.result(galleryReply.toString()),java.nio.charset.StandardCharsets.UTF_8)));
    pic.put("thought",true);
    check("Gallery excludes non-output parts and empty replies",GalleryImage.result(galleryReply.toString())==null && GalleryImage.result("{}")==null);
    pic.put("thought",false);
    candidate.put("finishReason","SAFETY");
    check("Gallery never publishes blocked output", GalleryImage.result(galleryReply.toString())==null);
    check("Image quota and access errors are distinct",GalleryImage.problem(429).contains("usage") && GalleryImage.problem(403).contains("permission"));
    check("Cinematic is opt-in on one camera contract",
        BetaSupport.supportedCamera("SM-S948B","S948BXXU7ZZLF",1750201000L,"17.5.02.1")
        && !BetaSupport.supportedCamera("SM-S948U","S948BXXU7ZZLF",1750201000L,"17.5.02.1")
        && !BetaSupport.supportedCamera("SM-S948B","other",1750201000L,"17.5.02.1")
        && !BetaSupport.supportedCamera("SM-S948B","S948BXXU7ZZLF",1750201001L,"17.5.02.1")
        && !BetaSupport.supportedCamera("SM-S948B","S948BXXU7ZZLF",1750201000L,null));
    check("Photo portrait only allows the verified 20271 flag",
        BetaSupport.allowPhotoPortrait(true,20271,false,"SUPPORT_AUTO_PORTRAIT")
        && !BetaSupport.allowPhotoPortrait(false,20271,false,BetaSupport.AUTO_PORTRAIT)
        && !BetaSupport.allowPhotoPortrait(true,20263,false,BetaSupport.AUTO_PORTRAIT)
        && !BetaSupport.allowPhotoPortrait(true,20272,false,BetaSupport.AUTO_PORTRAIT)
        && !BetaSupport.allowPhotoPortrait(true,20271,true,BetaSupport.AUTO_PORTRAIT));
    check("Photo portrait cannot affect framing or Portrait video",
        !BetaSupport.allowPhotoPortrait(true,20271,false,"SUPPORT_DYNAMIC_FRAME")
        && !BetaSupport.allowPhotoPortrait(true,20271,false,BetaSupport.LOOK)
        && !BetaSupport.allowPhotoPortrait(true,20271,false,null)
        && !Config.K_AUTO_PORTRAIT.equals(Config.K_PORTRAIT_24));
    check("Search people and pets finds Photo portrait",
        FeatureSearch.find("pets",false,java.util.Collections.emptyMap()).stream()
            .anyMatch(it -> Config.K_AUTO_PORTRAIT.equals(it.key)));
    check("Camera keeps all unrelated options and yields to another module",
        BetaSupport.allowCinema(true,false,BetaSupport.LOOK)
        && !BetaSupport.allowCinema(true,false,"unrelated")
        && !BetaSupport.allowCinema(false,false,BetaSupport.LOOK)
        && !BetaSupport.allowCinema(true,true,BetaSupport.LOOK));
    var labs = GalaxyLabsOverlapHelper.inspect(true, java.util.Map.of(
        "camera.portraitcinemalook",true,"settings.proactive",true,
        "memory.google",true,"photo.genvideo.google",true),false,"");
    check("Recognise 0.8.8 options separately", !labs.cameraFree()
        && labs.overlapsKey(GalaxyLabsOverlapHelper.KEY_PROACTIVE)
        && labs.overlapsKey(GalaxyLabsOverlapHelper.KEY_VIDEO_GOOGLE)
        && labs.overlapsKey(GalaxyLabsOverlapHelper.KEY_MEMORY_GOOGLE));
    check("One owner for both Portrait video switches",
        !GalaxyLabsOverlapHelper.inspect(true,java.util.Map.of("camera.portrait24fps",true),false,"").cameraFree()
        && GalaxyLabsOverlapHelper.inspect(true,java.util.Map.of("camera.portrait24fps",true,"enabled",false),false,"").cameraFree());
    check("Assistant fallback explains what is available",
        BetaSupport.assistantSummary(false).contains("unavailable") && BetaSupport.assistantSummary(true).contains("apps"));
    check("Search by tool or Samsung feature",
        AppTopic.BETA.matches("Cinematic look",false,false) && AppTopic.BETA.matches("Proactive",false,false)
        && AppTopic.BETA.matches("S27 wallpaper",false,false) && AppTopic.HEALTH.matches("mood",false,false)
        && AppTopic.GALLERY.matches("offline",false,false) && AppTopic.GALLERY.matches("Gemini video",false,false));
    check("Silent picker confirms only a changed Home screen with our own service",
        BetaSupport.changedToHomeVideo(2,3,true) && !BetaSupport.changedToHomeVideo(2,2,true)
        && !BetaSupport.changedToHomeVideo(-1,3,true) && !BetaSupport.changedToHomeVideo(2,3,false));
    check("Verified wallpaper names", S27Pack.entry(0).equals("image1/image_001.webp")
        && S27Pack.entry(9).equals("dex_image5/dex_image_005.webp")
        && S27Pack.entry(14).equals("infinity5/infinity_005.mp4"));
    boolean rejected=false;
    try { S27Pack.entry(15); } catch (IllegalArgumentException ok) { rejected=true; }
    check("Only the approved pack and known indices", rejected && S27Pack.matches(451833002L,S27Pack.DIGEST)
        && !S27Pack.matches(S27Pack.SIZE,"broken") && !S27Pack.matches(S27Pack.SIZE-1,S27Pack.DIGEST));
    var temp=java.nio.file.Files.createTempDirectory("wallpaper-");
    var zip=temp.resolve("pack.zip");
    var out=temp.resolve("still.webp");
    try {
      try(var stream=new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(zip))) {
        stream.putNextEntry(new java.util.zip.ZipEntry(S27Pack.entry(0)));
        stream.write(new byte[]{7,6,5});
        stream.closeEntry();
      }
      S27Pack.extract(zip.toFile(),0,out.toFile());
      check("Direct lookup only inside the selected archive",
          java.util.Arrays.equals(java.nio.file.Files.readAllBytes(out),new byte[]{7,6,5}));
      rejected=false;
      try { S27Pack.importPack(new java.io.ByteArrayInputStream(new byte[]{0}),zip.toFile()); }
      catch (java.io.IOException ok) { rejected=true; }
      check("Invalid import cannot replace an existing wallpaper pack",rejected && java.nio.file.Files.size(zip)>1);
    } finally {
      java.nio.file.Files.deleteIfExists(out);
      java.nio.file.Files.deleteIfExists(zip);
      java.nio.file.Files.deleteIfExists(temp);
    }
    rejected=false;
    try { StudioMedia.transfer(new java.io.ByteArrayInputStream(new byte[5]),new java.io.ByteArrayOutputStream(),4); }
    catch (java.io.IOException ok) { rejected=true; }
    check("Media copy is capped",rejected);
    check("Five to thirty slides, ten to sixty seconds", ShortFrames.validCount(5) && ShortFrames.validCount(30)
        && !ShortFrames.validCount(4) && !ShortFrames.validCount(31)
        && ShortFrames.timeUs(ShortFrames.PER_SLIDE*5)==10_000_000L
        && ShortFrames.timeUs(ShortFrames.PER_SLIDE*30)==60_000_000L);
    ShortFrames dark=new ShortFrames(2,2), light=new ShortFrames(2,2), blend=new ShortFrames(2,2);
    dark.convert(new int[4]);
    light.convert(new int[]{-1,-1,-1,-1});
    blend.blend(dark,light,2);
    check("BT601 black, white and neutral fade",
        (dark.data[0][0]&255)==16 && (light.data[0][0]&255)==235 && (blend.data[0][0]&255)==126
        && (blend.data[1][0]&255)==128 && (blend.data[2][0]&255)==128);
    var frame=java.nio.ByteBuffer.allocate(12);
    frame.position(1);
    blend.copyPlane(0,frame,4,1);
    check("Skip row padding and preserve offsets",frame.get(0)==0 && frame.get(2)==126
        && frame.get(3)==0 && frame.get(5)==126 && frame.get(6)==126 && frame.get(7)==0);
    ShortFrames red=new ShortFrames(4,2);
    int[] pixels=new int[8];
    java.util.Arrays.fill(pixels,0xffff0000);
    red.convert(pixels);
    var uv=java.nio.ByteBuffer.allocate(4);
    red.copyPlane(1,uv,4,2);
    uv.position(1);
    red.copyPlane(2,uv,4,2);
    check("Correct UV channels for interleaved encoder", (uv.get(0)&255)==90 && (uv.get(1)&255)==240
        && uv.get(0)==uv.get(2) && uv.get(1)==uv.get(3));
    var request=VideoRequest.body("  clouds  ",null,true);
    var format=request.getJSONObject("response_format");
    check("Five-second text-only request has no photo, credential or stored interaction",
        !request.getBoolean("store") && request.getJSONArray("input").length()==1 && !request.has("key")
        && "clouds".equals(request.getJSONArray("input").getJSONObject(0).getString("text"))
        && "video".equals(format.getString("type")) && "5s".equals(format.getString("duration"))
        && "9:16".equals(format.getString("aspect_ratio")) && !VideoRequest.ENDPOINT.contains("?"));
    var landscape=VideoRequest.body("Clouds","AA==",false);
    check("Optional photo and landscape request",landscape.getJSONArray("input").length()==2
        && landscape.getJSONArray("input").getJSONObject(0).getString("mime_type").equals("image/jpeg")
        && landscape.getJSONObject("response_format").getString("aspect_ratio").equals("16:9"));
    rejected=false;
    try { VideoRequest.body(" ",null,true); } catch(IllegalArgumentException ok) { rejected=true; }
    check("No blank prompts",rejected);
    var clip=new org.json.JSONObject().put("type","video").put("mime_type","video/mp4").put("data","AA==");
    var step=new org.json.JSONObject().put("type","model_output").put("content",new org.json.JSONArray().put(clip));
    var response=new org.json.JSONObject().put("status","completed").put("steps",new org.json.JSONArray().put(step));
    check("Decode a completed model video", "AA==".equals(VideoRequest.video(response)));
    step.put("type","user_input");
    check("Ignore input media", VideoRequest.video(response)==null);
    step.put("type","model_output");
    check("Ignore failures, incomplete output and non-video content",
        VideoRequest.video(response.put("status","in_progress"))==null
        && VideoRequest.video(response.put("status","completed").put("error","blocked"))==null
        && VideoRequest.video(response.put("error",org.json.JSONObject.NULL).put("steps",new org.json.JSONArray()))==null);
    check("Quota and access have separate explanations", VideoRequest.failure(429).contains("quota")
        && VideoRequest.failure(403).contains("billing"));
    testVideoPipelineAndErrors();
    testAskBixbyReopenStates();
    check("Call app lists use exact package entries and do not accept package prefixes",
        SamsungStatus.whatsApp("x;com.whatsapp;other")==SamsungStatus.Listing.INCLUDED
        && SamsungStatus.whatsApp("com.whatsapp.w4b;fake.com.whatsapp")==SamsungStatus.Listing.EXCLUDED
        && SamsungStatus.whatsApp(null)==SamsungStatus.Listing.UNKNOWN
        && SamsungStatus.whatsApp("")==SamsungStatus.Listing.UNKNOWN);
    check("An inaccessible or missing Galaxy Labs setting is unknown",
        SamsungStatus.selection(null, "phone.caller")==SamsungStatus.Selection.UNKNOWN
        && SamsungStatus.selection(java.util.Map.of("enabled",true), "phone.caller")==SamsungStatus.Selection.UNKNOWN
        && SamsungStatus.selection(java.util.Map.of("phone.caller","yes"),"phone.caller")==SamsungStatus.Selection.UNKNOWN);
    check("Galaxy Labs selection respects its master switch",
        SamsungStatus.selection(java.util.Map.of("enabled",false,"phone.caller",true),"phone.caller")==SamsungStatus.Selection.DISABLED
        && SamsungStatus.selection(java.util.Map.of("phone.caller",true),"phone.caller")==SamsungStatus.Selection.SELECTED
        && SamsungStatus.selection(java.util.Map.of("phone.caller",false),"phone.caller")==SamsungStatus.Selection.UNSELECTED);
    check("Content Credentials distinguishes app, Cloud Core, service and permission",
        SamsungStatus.credentials(false,true,true,true)==SamsungStatus.Access.MISSING_APP
        && SamsungStatus.credentials(true,false,true,true)==SamsungStatus.Access.MISSING_CORE
        && SamsungStatus.credentials(true,true,false,true)==SamsungStatus.Access.MISSING_SERVICE
        && SamsungStatus.credentials(true,true,true,false)==SamsungStatus.Access.NO_GRANT
        && SamsungStatus.credentials(true,true,true,true)==SamsungStatus.Access.GRANTED);
    check("Calls shows the real Phone options without the Internet developer menu",
        FeatureSearch.find("calls",false,java.util.Map.of()).stream().noneMatch(hit -> Config.K_BROWSER_DEV_MENU.equals(hit.key))
        && FeatureSearch.find("browser developer",false,java.util.Map.of()).stream().anyMatch(hit -> Config.K_BROWSER_DEV_MENU.equals(hit.key))
        && FeatureSearch.find("start checking for scams",false,java.util.Map.of()).get(0).title.equals(FeatureSearch.CALL_MENU)
        && FeatureSearch.find("scam guard",true,java.util.Map.of()).isEmpty());
    check("Labs and Quick panel can be found by their native feature names",
        FeatureSearch.find("data to use",false,java.util.Map.of()).get(0).title.equals(FeatureSearch.GALAXY_TOOLS)
        && FeatureSearch.find("content credentials",false,java.util.Map.of()).get(0).title.equals(FeatureSearch.GALAXY_TOOLS)
        && FeatureSearch.find("whatsapp quick panel",false,java.util.Map.of()).get(0).title.equals(FeatureSearch.CALL_MENU)
        && Config.CallGate.VOICEMAIL.key.equals(FeatureSearch.find("voicemail",false,java.util.Map.of()).get(0).key)
        && FeatureSearch.find("voicemail",false,java.util.Map.of()).stream().anyMatch(hit -> FeatureSearch.CALL_MENU.equals(hit.title)));
    check("Global search finds setup, system settings and support without changing preferences",
        FeatureSearch.find("installation",false,java.util.Map.of()).stream().anyMatch(hit ->
            "Getting started".equals(hit.title) && "Setup & verification".equals(hit.section))
        && FeatureSearch.find("smart replies",false,java.util.Map.of()).get(0).group==AppTopic.SYSTEM
        && FeatureSearch.find("coffee",false,java.util.Map.of()).get(0).group==AppTopic.TOOLS
        && FeatureSearch.find("coffee",true,java.util.Map.of()).isEmpty()
        && FeatureSearch.find("haptics",true,java.util.Map.of(Config.K_HAPTICS,false)).isEmpty());
    check("Superuser finds the illustrated guide and Galaxy Labs finds downloads",
        FeatureSearch.find("superuser",false,java.util.Map.of()).stream().anyMatch(hit ->
            "Getting started".equals(hit.title) && "Setup & verification".equals(hit.section))
        && FeatureSearch.find("galaxy labs download",false,java.util.Map.of()).stream().anyMatch(hit ->
            "Setup & downloads".equals(hit.title) && "Setup & verification".equals(hit.section)));
    check("Tour resources include six genuinely animated GIFs",
        java.util.List.of("install","module","scope","setup","switch","search").stream().allMatch(name -> {
            try (var stream=javax.imageio.ImageIO.createImageInputStream(new java.io.File(
                    "app/src/full/res/drawable-nodpi/tour_"+name+".gif"))) {
                var reader=javax.imageio.ImageIO.getImageReadersByFormatName("gif").next();
                try {
                    reader.setInput(stream);
                    return reader.getNumImages(true)>2 && reader.getWidth(0)==640 && reader.getHeight(0)==316;
                } finally { reader.dispose(); }
            } catch (Exception e) { return false; }
        }));
    testCoffeePromptAndFlavorIsolation();
    testSetupHelpAndGalaxyLabs0810();
  }

  static final class MockPendingStore implements VideoEngine.PendingStore {
    VideoEngine.PendingJob saved;
    int saves;
    int clears;
    @Override public void save(VideoEngine.PendingJob job) { saved = job; saves++; }
    @Override public VideoEngine.PendingJob load() { return saved; }
    @Override public void clear() { saved = null; clears++; }
  }

  static final class MockTransport implements VideoEngine.Transport {
    int postCount;
    int getCount;
    int downloadCount;
    String lastPostUrl;
    String lastGetUrl;
    String lastDownloadUrl;
    java.util.function.Function<String, VideoEngine.HttpReply> onPost;
    java.util.function.Function<String, VideoEngine.HttpReply> onGet;
    java.util.function.BiFunction<String, java.io.File, Long> onDownload;
    java.io.IOException postException;
    java.io.IOException getException;
    java.io.IOException downloadException;

    @Override public VideoEngine.HttpReply postJson(String url, String apiKey, byte[] body, int maxBytes) throws java.io.IOException {
      postCount++;
      lastPostUrl = url;
      if (postException != null) throw postException;
      return onPost.apply(url);
    }
    @Override public VideoEngine.HttpReply getJson(String url, String apiKey, int maxBytes) throws java.io.IOException {
      getCount++;
      lastGetUrl = url;
      if (getException != null) throw getException;
      return onGet.apply(url);
    }
    @Override public long downloadToFile(String url, String apiKey, java.io.File out, long maxBytes) throws java.io.IOException {
      downloadCount++;
      lastDownloadUrl = url;
      if (downloadException != null) throw downloadException;
      return onDownload.apply(url, out);
    }
  }

  static String inlineVideoJson(String mime, String base64, String id) {
    var part = new org.json.JSONObject().put("type", "video").put("data", base64);
    if (mime != null) part.put("mime_type", mime);
    var step = new org.json.JSONObject().put("type", "model_output")
        .put("content", new org.json.JSONArray().put(part));
    var root = new org.json.JSONObject().put("status", "completed")
        .put("steps", new org.json.JSONArray().put(step));
    if (id != null) root.put("id", id);
    return root.toString();
  }

  static String uriVideoJson(String uri, String id) {
    var part = new org.json.JSONObject().put("type", "video").put("mime_type", "video/mp4").put("uri", uri);
    var step = new org.json.JSONObject().put("type", "model_output")
        .put("content", new org.json.JSONArray().put(part));
    var root = new org.json.JSONObject().put("status", "completed")
        .put("steps", new org.json.JSONArray().put(step));
    if (id != null) root.put("id", id);
    return root.toString();
  }

  static void testVideoPipelineAndErrors() throws Exception {
    java.io.File work = java.nio.file.Files.createTempFile("vid-test-", ".mp4").toFile();
    byte[] sampleMp4 = new byte[]{0, 0, 0, 24, 'f', 't', 'y', 'p', 'm', 'p', '4', '2', 1, 2, 3, 4};
    String sampleB64 = java.util.Base64.getEncoder().encodeToString(sampleMp4);
    String secret = "SECRET_PAYLOAD_DO_NOT_LEAK_991";
    long[] now = {1_000_000L};
    VideoEngine.Clock clock = () -> now[0];
    VideoEngine.Sleeper noSleep = ms -> {};
    try {
      // 1. Invalid key (401 and 400 API_KEY_INVALID) without leaking raw error message
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(401, "{\"error\":{\"status\":\"UNAUTHENTICATED\",\"message\":\"" + secret + "\"}}");
        MockPendingStore store = new MockPendingStore();
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/1", store, noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var r401 = engine.generate("fake-key", "Sam walking by the river", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(400, "{\"error\":{\"status\":\"INVALID_ARGUMENT\",\"details\":[{\"reason\":\"API_KEY_INVALID\"}],\"message\":\"" + secret + "\"}}");
        var r400 = engine.generate("fake-key", "Sam walking by the river", null, true, work);
        check("Video invalid key maps 401 and 400 API_KEY_INVALID without retry or payload leak",
            !r401.ok && r401.outcome == VideoRequest.Outcome.INVALID_KEY && r401.stage == VideoRequest.Stage.REQUEST
            && !r401.userMessage.contains(secret) && r401.userMessage.toLowerCase().contains("key")
            && !r400.ok && r400.outcome == VideoRequest.Outcome.INVALID_KEY && r400.stage == VideoRequest.Stage.REQUEST
            && !r400.userMessage.contains(secret) && tr.postCount == 2);
      }

      // 2. Unavailable model (404 NOT_FOUND and 403 PERMISSION_DENIED)
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(404, "{\"error\":{\"status\":\"NOT_FOUND\",\"message\":\"" + secret + "\"}}");
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/2", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var r404 = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(403, "{\"error\":{\"status\":\"PERMISSION_DENIED\",\"message\":\"" + secret + "\"}}");
        var r403 = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video unavailable model handles 404 and 403 paid-tier billing error cleanly",
            !r404.ok && r404.outcome == VideoRequest.Outcome.UNAVAILABLE_MODEL && r404.stage == VideoRequest.Stage.REQUEST
            && !r404.userMessage.contains(secret)
            && !r403.ok && r403.outcome == VideoRequest.Outcome.UNAVAILABLE_MODEL && r403.stage == VideoRequest.Stage.REQUEST
            && r403.userMessage.toLowerCase().contains("billing") && !r403.userMessage.contains(secret));
      }

      // 3. Quota (429 RESOURCE_EXHAUSTED)
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(429, "{\"error\":{\"status\":\"RESOURCE_EXHAUSTED\",\"message\":\"" + secret + "\"}}");
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/3", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var r = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video quota reports stage REQUEST and quota message without retry",
            !r.ok && r.outcome == VideoRequest.Outcome.QUOTA && r.stage == VideoRequest.Stage.REQUEST
            && r.userMessage.toLowerCase().contains("quota") && !r.userMessage.contains(secret) && tr.postCount == 1);
      }

      // 4. Invalid schema (HTTP 400 + local blank prompt / oversized JPEG before POST)
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(400, "{\"error\":{\"status\":\"INVALID_ARGUMENT\",\"message\":\"" + secret + "\"}}");
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/4", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var rBlank = engine.generate("fake-key", "   ", null, true, work);
        var rSchema = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video invalid schema rejects blank prompt locally and classifies HTTP 400",
            !rBlank.ok && rBlank.outcome == VideoRequest.Outcome.INVALID_SCHEMA && rBlank.stage == VideoRequest.Stage.PREPARE
            && tr.postCount == 1
            && !rSchema.ok && rSchema.outcome == VideoRequest.Outcome.INVALID_SCHEMA && rSchema.stage == VideoRequest.Stage.REQUEST
            && !rSchema.userMessage.contains(secret));
      }

      // 5. Pending interaction -> polls GET and completes with strictly 1 POST; also manual resume without POST
      {
        MockTransport tr = new MockTransport();
        MockPendingStore store = new MockPendingStore();
        int[] gets = {0};
        tr.onPost = u -> new VideoEngine.HttpReply(200, "{\"id\":\"v1_job_42\",\"status\":\"in_progress\"}");
        tr.onGet = u -> {
          gets[0]++;
          if (gets[0] == 1) return new VideoEngine.HttpReply(200, "{\"id\":\"v1_job_42\",\"status\":\"in_progress\"}");
          return new VideoEngine.HttpReply(200, inlineVideoJson("video/mp4; codecs=avc1", sampleB64, "v1_job_42"));
        };
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/pending", store, noSleep, clock, 4096, 4096, 3, 0, 2, 0);
        var r = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video pending polls GET until completed with exactly one POST and clears store",
            r.ok && "content://saved/pending".equals(r.savedUri) && tr.postCount == 1 && tr.getCount == 2
            && store.saved == null && store.saves >= 1 && store.clears >= 1
            && java.util.Arrays.equals(sampleMp4, java.nio.file.Files.readAllBytes(work.toPath())));

        // Exhausted poll budget keeps job saved, then resumePending issues zero POSTs
        MockTransport tr2 = new MockTransport();
        MockPendingStore store2 = new MockPendingStore();
        tr2.onPost = u -> new VideoEngine.HttpReply(200, "{\"id\":\"v1_job_99\",\"status\":\"requires_action\"}");
        tr2.onGet = u -> new VideoEngine.HttpReply(200, "{\"id\":\"v1_job_99\",\"status\":\"in_progress\"}");
        var engine2 = new VideoEngine(tr2, f -> {}, f -> "content://saved/resumed", store2, noSleep, clock, 4096, 4096, 1, 0, 2, 0);
        var pendingRes = engine2.generate("fake-key", "Sam waves", null, true, work);
        var savedBeforeResume = store2.saved;
        var blockedDuplicate = engine2.generate("fake-key", "Second clip", null, true, work);
        check("Existing pending video cannot be replaced by a second paid request",
            blockedDuplicate.outcome == VideoRequest.Outcome.PENDING
            && blockedDuplicate.stage == VideoRequest.Stage.PREPARE
            && tr2.postCount == 1 && store2.saved == savedBeforeResume);
        tr2.postCount = 0;
        tr2.onGet = u -> new VideoEngine.HttpReply(200, inlineVideoJson("video/mp4", sampleB64, "v1_job_99"));
        var resumed = engine2.resumePending("fake-key", work);
        check("Video resumePending recovers saved job with zero POST requests",
            !pendingRes.ok && pendingRes.outcome == VideoRequest.Outcome.PENDING && pendingRes.stage == VideoRequest.Stage.POLLING
            && savedBeforeResume != null && "v1_job_99".equals(savedBeforeResume.interactionId)
            && resumed.ok && "content://saved/resumed".equals(resumed.savedUri) && tr2.postCount == 0 && store2.saved == null);
      }

      // 6. Blocked (HTTP 400 safety AND HTTP 200 status=failed with errors[].code=prohibited_content)
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(400, "{\"error\":{\"code\":\"safety\",\"message\":\"" + secret + "\"}}");
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/6", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var rHttp = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, "{\"status\":\"failed\",\"errors\":[{\"code\":\"prohibited_content\",\"message\":\"" + secret + "\"}]}");
        var rBody = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video blocked handles HTTP 400 safety and status=failed errors[] without leaking text",
            !rHttp.ok && rHttp.outcome == VideoRequest.Outcome.BLOCKED && !rHttp.userMessage.contains(secret)
            && !rBody.ok && rBody.outcome == VideoRequest.Outcome.BLOCKED && !rBody.userMessage.contains(secret));
      }

      // 7. Malformed response (HTML, missing steps, unexpected status, bad base64, untrusted uri)
      {
        MockTransport tr = new MockTransport();
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/7", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        tr.onPost = u -> new VideoEngine.HttpReply(200, "<html>oops</html>");
        var rHtml = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, "{\"status\":\"completed\"}");
        var rNoSteps = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, "{\"status\":\"weird_state\",\"steps\":[]}");
        var rStatus = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, inlineVideoJson("video/mp4", "!!!bad-b64!!!", null));
        var rBadB64 = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, uriVideoJson("https://evil.example/v.mp4", null));
        var rBadUri = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video malformed catches HTML, missing steps, unexpected status, bad base64 and untrusted URI",
            rHtml.outcome == VideoRequest.Outcome.MALFORMED_RESPONSE && rHtml.stage == VideoRequest.Stage.RESPONSE
            && rNoSteps.outcome == VideoRequest.Outcome.MALFORMED_RESPONSE && rNoSteps.stage == VideoRequest.Stage.RESPONSE
            && rStatus.outcome == VideoRequest.Outcome.MALFORMED_RESPONSE && rStatus.stage == VideoRequest.Stage.RESPONSE
            && rBadB64.outcome == VideoRequest.Outcome.MALFORMED_RESPONSE && rBadB64.stage == VideoRequest.Stage.DECODE
            && rBadUri.outcome == VideoRequest.Outcome.MALFORMED_RESPONSE && rBadUri.stage == VideoRequest.Stage.RESPONSE);
      }

      // 8. Timeout (never auto-retries POST!)
      {
        MockTransport tr = new MockTransport();
        tr.postException = new java.net.SocketTimeoutException("read timed out");
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/8", new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var r = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video timeout reports TIMEOUT stage REQUEST with zero auto-retry",
            !r.ok && r.outcome == VideoRequest.Outcome.TIMEOUT && r.stage == VideoRequest.Stage.REQUEST
            && tr.postCount == 1 && r.userMessage.toLowerCase().contains("timed out")
            && r.userMessage.toLowerCase().contains("no automatic retry"));
      }

      // 9. Oversized response, decoded inline video, and downloaded file
      {
        MockTransport tr = new MockTransport();
        tr.postException = new VideoEngine.OversizedException();
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/9", new MockPendingStore(), noSleep, clock, 4096, 8, 2, 0, 2, 0);
        var rResp = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.postException = null;
        tr.onPost = u -> new VideoEngine.HttpReply(200, inlineVideoJson("video/mp4", sampleB64, null));
        var rDec = engine.generate("fake-key", "Sam waves", null, true, work);
        tr.onPost = u -> new VideoEngine.HttpReply(200, uriVideoJson("https://generativelanguage.googleapis.com/v1beta/files/abc_123:download?alt=media", null));
        tr.onGet = u -> new VideoEngine.HttpReply(200, "{\"state\":\"ACTIVE\"}");
        tr.downloadException = new VideoEngine.OversizedException();
        var rDl = engine.generate("fake-key", "Sam waves", null, true, work);
        check("Video oversized catches response, inline decode and download limits",
            rResp.outcome == VideoRequest.Outcome.OVERSIZED && rResp.stage == VideoRequest.Stage.RESPONSE
            && rDec.outcome == VideoRequest.Outcome.OVERSIZED && rDec.stage == VideoRequest.Stage.DECODE
            && rDl.outcome == VideoRequest.Outcome.OVERSIZED && rDl.stage == VideoRequest.Stage.DOWNLOAD);
      }

      // 10. Failed validation (unplayable MP4 skips publisher) and failed MediaStore publish
      {
        MockTransport tr = new MockTransport();
        tr.onPost = u -> new VideoEngine.HttpReply(200, inlineVideoJson("video/mp4", sampleB64, null));
        int[] publishCalls = {0};
        var engBadMp4 = new VideoEngine(tr, f -> { throw new java.io.IOException("not mp4"); },
            f -> { publishCalls[0]++; return "content://never"; }, new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var rVal = engBadMp4.generate("fake-key", "Sam waves", null, true, work);
        var engSaveFail = new VideoEngine(tr, f -> {},
            f -> { throw new java.io.IOException("disk full"); }, new MockPendingStore(), noSleep, clock, 4096, 4096, 2, 0, 2, 0);
        var rSave = engSaveFail.generate("fake-key", "Sam waves", null, true, work);
        check("Video failed validation blocks publish and failed save reports stage SAVE",
            !rVal.ok && rVal.outcome == VideoRequest.Outcome.FAILED_SAVE && rVal.stage == VideoRequest.Stage.VALIDATE
            && publishCalls[0] == 0
            && !rSave.ok && rSave.outcome == VideoRequest.Outcome.FAILED_SAVE && rSave.stage == VideoRequest.Stage.SAVE
            && rSave.userMessage.toLowerCase().contains("save failed"));
      }

      // 11. URI delivery happy path (PROCESSING -> ACTIVE -> download -> validate -> publish) + redirect/key safety
      {
        MockTransport tr = new MockTransport();
        MockPendingStore store = new MockPendingStore();
        int[] metaCalls = {0};
        tr.onPost = u -> new VideoEngine.HttpReply(200, uriVideoJson("https://generativelanguage.googleapis.com/v1beta/files/abc_123:download?alt=media", "v1_uri_1"));
        tr.onGet = u -> {
          metaCalls[0]++;
          return new VideoEngine.HttpReply(200, metaCalls[0] == 1 ? "{\"state\":\"PROCESSING\"}" : "{\"state\":\"ACTIVE\"}");
        };
        tr.onDownload = (u, out) -> {
          try {
            java.nio.file.Files.write(out.toPath(), sampleMp4);
            return (long) sampleMp4.length;
          } catch (java.io.IOException e) { throw new RuntimeException(e); }
        };
        var engine = new VideoEngine(tr, f -> {}, f -> "content://saved/uri", store, noSleep, clock, 4096, 4096, 2, 0, 3, 0);
        var r = engine.generate("fake-key", "Sam waves", null, false, work);
        check("Video URI delivery polls PROCESSING to ACTIVE, downloads, validates and clears pending store",
            r.ok && "content://saved/uri".equals(r.savedUri) && tr.postCount == 1 && tr.getCount == 2
            && tr.downloadCount == 1 && store.saved == null
            && java.util.Arrays.equals(sampleMp4, java.nio.file.Files.readAllBytes(work.toPath())));
        check("Video redirect and API key guards restrict hosts strictly to Google HTTPS",
            VideoRequest.shouldSendApiKey("https://generativelanguage.googleapis.com/v1beta/interactions")
            && !VideoRequest.shouldSendApiKey("https://storage.googleapis.com/bucket/video.mp4")
            && !VideoRequest.shouldSendApiKey("http://generativelanguage.googleapis.com/v1beta/interactions")
            && !VideoRequest.shouldSendApiKey("https://user@generativelanguage.googleapis.com/v1beta/interactions")
            && VideoRequest.isSafeDownloadRedirect("https://storage.googleapis.com/bucket/video.mp4")
            && VideoRequest.isSafeDownloadRedirect("https://lh3.googleusercontent.com/video")
            && !VideoRequest.isSafeDownloadRedirect("https://evilgoogleapis.com/video")
            && !VideoRequest.isSafeDownloadRedirect("http://storage.googleapis.com/video")
            && !VideoRequest.isSafeDownloadRedirect("https://evil.example/video")
            && "abc_123".equals(VideoRequest.parseFileId("files/abc_123"))
            && "abc_123".equals(VideoRequest.parseFileId("https://generativelanguage.googleapis.com/v1beta/files/abc_123"))
            && VideoRequest.parseFileId("https://evil.example/v1beta/files/abc_123") == null
            && VideoRequest.parseFileId("files/../secret") == null);
      }
    } finally {
      work.delete();
    }
  }

  static void testAskBixbyReopenStates() {
    var stVerified = AskBixbyDiagnostics.lastObservationState("a", "a", 100, 101, "verified", true);
    var stFailed = AskBixbyDiagnostics.lastObservationState("a", "a", 100, 101, "failed", null);
    var stIncomplete = AskBixbyDiagnostics.lastObservationState("a", "a", 100, 101, "incomplete", false);
    var stLegacyTrue = AskBixbyDiagnostics.lastObservationState("a", "a", 100, 101, null, true);
    var stMismatch = AskBixbyDiagnostics.lastObservationState("b", "a", 100, 101, "verified", true);
    var stExpired = AskBixbyDiagnostics.lastObservationState("a", "a", 100, 100 + AskBixbyDiagnostics.MAX_AGE_MS, "verified", true);
    var gUnv = AskBixbyDiagnostics.evaluateState(36, 20271, false, "ok", "6.3.50", "5.0.10.86", "System", true, true, true, true, "sep_basic", AskBixbyDiagnostics.OnboardingState.UNVERIFIED).gates.get(2);
    var gFail = AskBixbyDiagnostics.evaluateState(36, 20271, false, "ok", "6.3.50", "5.0.10.86", "System", true, true, true, true, "sep_basic", stFailed).gates.get(2);
    var gInc = AskBixbyDiagnostics.evaluateState(36, 20271, false, "ok", "6.3.50", "5.0.10.86", "System", true, true, true, true, "sep_basic", stIncomplete).gates.get(2);
    var gVer = AskBixbyDiagnostics.evaluateState(36, 20271, false, "ok", "6.3.50", "5.0.10.86", "System", true, true, true, true, "sep_basic", stVerified).gates.get(2);
    check("Ask Bixby distinguishes unverified, check failed, incomplete and verified across reopen",
        stVerified == AskBixbyDiagnostics.OnboardingState.VERIFIED
        && stFailed == AskBixbyDiagnostics.OnboardingState.CHECK_FAILED
        && stIncomplete == AskBixbyDiagnostics.OnboardingState.INCOMPLETE
        && stLegacyTrue == AskBixbyDiagnostics.OnboardingState.VERIFIED
        && stMismatch == AskBixbyDiagnostics.OnboardingState.UNVERIFIED
        && stExpired == AskBixbyDiagnostics.OnboardingState.UNVERIFIED
        && gUnv.state == DiagState.UNKNOWN && "Not verified".equals(gUnv.badge)
        && gFail.state == DiagState.FAILED && "Check failed".equals(gFail.badge)
        && gInc.state == DiagState.WARNING && "Needs setup".equals(gInc.badge)
        && gVer.state == DiagState.PASSED && gVer.badge == null);
  }

  static void testCoffeePromptAndFlavorIsolation() throws Exception {
    long now = 10_000_000_000L;
    check("CoffeePrompt eligibility respects first run, session guard, 3-day cooldown, opt-out and clock rollback",
        CoffeePromptPolicy.shouldShowOnStartup(false, false, 0L, now)
        && !CoffeePromptPolicy.shouldShowOnStartup(false, true, 0L, now)
        && !CoffeePromptPolicy.shouldShowOnStartup(true, false, 0L, now)
        && !CoffeePromptPolicy.shouldShowOnStartup(false, false, now - CoffeePromptPolicy.COOLDOWN_MS + 1L, now)
        && CoffeePromptPolicy.shouldShowOnStartup(false, false, now - CoffeePromptPolicy.COOLDOWN_MS, now)
        && !CoffeePromptPolicy.shouldShowOnStartup(false, false, now + 1000L, now));
    String fullMenu = java.nio.file.Files.readString(java.nio.file.Path.of("app/src/full/res/menu/menu_settings_toolbar.xml"));
    String playMenu = java.nio.file.Files.readString(java.nio.file.Path.of("app/src/play/res/menu/menu_settings_toolbar.xml"));
    int coffeeIdx = fullMenu.indexOf("action_buy_me_coffee");
    int endItemIdx = fullMenu.indexOf("/>", coffeeIdx);
    String coffeeBlock = (coffeeIdx >= 0 && endItemIdx > coffeeIdx) ? fullMenu.substring(coffeeIdx, endItemIdx) : "";
    check("Full toolbar shows untinted Buy Me a Coffee corner action and Play menu excludes it",
        coffeeBlock.contains("showAsAction=\"always\"")
        && !coffeeBlock.contains("android:icon=")
        && !playMenu.toLowerCase(java.util.Locale.US).contains("coffee"));
  }

  static void testSetupHelpAndGalaxyLabs0810() throws Exception {
    String ctx = SetupHelpClient.buildContextSummary(
        "SM-S948B", 37, "9.5", 20271, true, true, false, true, true, 1, 8);
    String prompt = SetupHelpClient.buildPrompt(ctx, "Sam asks why Gallery Gen video does nothing.");
    boolean rejectedBlank = false;
    try { SetupHelpClient.buildPrompt(ctx, "   "); } catch (IllegalArgumentException ok) { rejectedBlank = true; }
    boolean rejectedLong = false;
    try { SetupHelpClient.buildPrompt(ctx, "a".repeat(SetupHelpClient.MAX_QUESTION + 1)); } catch (IllegalArgumentException ok) { rejectedLong = true; }
    check("SetupHelpClient resolves model safely, enforces privacy/safety rules and validates questions",
        SetupHelpClient.DEFAULT_MODEL.equals(SetupHelpClient.resolveModel(null))
        && SetupHelpClient.DEFAULT_MODEL.equals(SetupHelpClient.resolveModel("bad model/../../x"))
        && "gemini-3.6-flash".equals(SetupHelpClient.resolveModel(" gemini-3.6-flash "))
        && SetupHelpClient.PRESETS.length == 5
        && ctx.contains("Device model: SM-S948B")
        && ctx.contains("Galaxy Labs installed: yes")
        && prompt.contains("KernelSU soft reboot")
        && prompt.contains("Zoom Enhancer OFF")
        && prompt.contains("adb install --no-incremental -r")
        && prompt.contains("banking")
        && prompt.contains("Sam asks why Gallery Gen video does nothing.")
        && rejectedBlank && rejectedLong
        && SetupHelpClient.ask("", null, ctx, "Help").toLowerCase(java.util.Locale.US).contains("key"));

    check("Setup questions catch common pasted secrets before transmission",
        SetupHelpClient.mayContainCredential("please check AQ." + "a".repeat(24))
        && SetupHelpClient.mayContainCredential("Bearer " + "b".repeat(24))
        && !SetupHelpClient.mayContainCredential("Where can I set up my Gemini key?"));
    boolean playHasSetupHelp = false;
    try (var stream = java.nio.file.Files.walk(java.nio.file.Path.of("app/src/play"))) {
      for (java.nio.file.Path p : stream.toArray(java.nio.file.Path[]::new)) {
        if (java.nio.file.Files.isRegularFile(p)) {
          String text = java.nio.file.Files.readString(p);
          if (text.contains("SetupHelp")) { playHasSetupHelp = true; break; }
        }
      }
    }
    check("Play flavor contains zero references to SetupHelp", !playHasSetupHelp);

    var gl0810 = GalaxyLabsOverlapHelper.inspect(true, java.util.Map.of(
        GalaxyLabsOverlapHelper.KEY_PHOTO_GENVIDEO, true,
        GalaxyLabsOverlapHelper.KEY_GENVIDEO_ENTRY, true,
        GalaxyLabsOverlapHelper.KEY_HEALTH_ENTRY, true,
        GalaxyLabsOverlapHelper.KEY_KEYBOARD_REFINE, true,
        GalaxyLabsOverlapHelper.KEY_WEATHER_DEMO, true), false, "");
    check("Galaxy Labs 0.8.10 new overlap keys are monitored and labeled",
        gl0810.overlapsKey(GalaxyLabsOverlapHelper.KEY_PHOTO_GENVIDEO)
        && gl0810.overlapsKey(GalaxyLabsOverlapHelper.KEY_GENVIDEO_ENTRY)
        && gl0810.overlapsKey(GalaxyLabsOverlapHelper.KEY_HEALTH_ENTRY)
        && gl0810.overlapsKey(GalaxyLabsOverlapHelper.KEY_KEYBOARD_REFINE)
        && gl0810.overlapsKey(GalaxyLabsOverlapHelper.KEY_WEATHER_DEMO));
  }

  static void testModuleStatus() {
    String both = "module|zygisksu|installed|seen|1.5.0\nmodule|zygisk_vector|installed|unverified|v2.2\n";
    check("ZygiskNext daemon and version", ModuleProbe.read(both, ModuleProbe.NEXT, null)
        .summary.equals("Installed (1.5.0) · Daemon running"));
    check("Vector without a manager", ModuleProbe.read(both, ModuleProbe.VECTOR, null)
        .summary.equals("Installed (v2.2) · Runtime unverified"));
    check("Manager alone is not a module", !ModuleProbe.read("failed", ModuleProbe.VECTOR, "2").detected);
    check("Permission denied is unknown", ModuleProbe.read(null, ModuleProbe.NEXT, null)
        .summary.equals("Module status unknown"));
    check("Temporary daemon", ModuleProbe.read("module|zygisk_vector|unknown|seen|", ModuleProbe.VECTOR, null)
        .summary.startsWith("Daemon running"));
    check("Other framework ignored", !ModuleProbe.read("module|zygisk_lsposed|installed|seen|2", ModuleProbe.VECTOR, null).detected);
    check("Disabled takes precedence", ModuleProbe.read("module|zygisksu|disabled|seen|2", ModuleProbe.NEXT, null)
        .summary.startsWith("Disabled"));
    for (String state : new String[]{"pending", "removing", "updating", "absent", "unknown"}) {
      check("No false success for " + state, !ModuleProbe.read("module|zygisksu|" + state + "|unverified|",
          ModuleProbe.NEXT, null).detected);
    }
    check("Invalid version ignored", !ModuleProbe.read("module|zygisksu|installed|seen|<bad>", ModuleProbe.NEXT, null)
        .summary.contains("bad"));
  }
  public static void main(String[] a) throws Exception {
    check("Bottom bar scrim follows the row through reversal, clipping and zero-height layout",
        ScrollNavigation.scrimAlpha(0f, 0) == 255 && ScrollNavigation.scrimAlpha(-1f, 68) == 255
        && ScrollNavigation.scrimAlpha(34f, 68) == 128 && ScrollNavigation.scrimAlpha(68f, 68) == 0
        && ScrollNavigation.scrimAlpha(79f, 68) == 0);
    check("Leave short lists and shallow split panes clear of the return button",
        !ScrollNavigation.needsButton(500,552,52) && !ScrollNavigation.needsButton(155,900,52)
        && ScrollNavigation.needsButton(156,209,52) && ScrollNavigation.needsButton(720,1400,52));
    check("Wallet is excluded even with broad app scope",
        Config.isBlocked("com.google.android.apps.walletnfcrel", null)
        && Config.isBlocked("com.google.android.apps.nbu.paisa.user", null));
    check("No XML boosts on first use", !Config.D_FF_SEP_BASIC_BOOST && !Config.D_FF_EDGE_PANEL_BOOST);
    check("Equal actions stack when the longer label needs both columns",
        WindowPolicy.inlineButtons(248,120,64,8) && !WindowPolicy.inlineButtons(247,64,120,8)
        && !WindowPolicy.inlineButtons(0,0,0,8));
    check("Apply and setup never overlay a result with a glow",
        !WindowPolicy.allowFeedbackGlow(true,false) && !WindowPolicy.allowFeedbackGlow(false,true)
        && WindowPolicy.allowFeedbackGlow(false,false));

    testModuleStatus();
    testCreationTools();
    for (HealthShortcut shortcut : HealthShortcut.values()) {
        check("Health search opens " + shortcut.title, FeatureSearch.find(shortcut.title,false,java.util.Map.of())
            .stream().anyMatch(hit -> hit.group == AppTopic.HEALTH && hit.title.equals(shortcut.title)));
    }
    check("Health routes distinguish settings, mood and check-in",
        HealthShortcut.SETTINGS.action.endsWith(".intent.action.SETTINGS")
        && HealthShortcut.MOOD.action.endsWith(".action.MOOD_LAUNCH_MAIN_SCREEN")
        && HealthShortcut.CHECK_IN.action.endsWith(".action.MOOD_CHECK_IN")
        && HealthShortcut.SETTINGS.directions().contains("Health assist")
        && HealthShortcut.CHECK_IN.directions().contains("Check in")
        && HealthShortcut.MOOD.directions().contains("Mindfulness"));
    var zoomHits=FeatureSearch.find("ZooM",false,java.util.Map.of());
    check("Search opens Zoom directly",zoomHits.size()==1 && zoomHits.get(0).title.equals("Zoom Enhancer"));
    check("Shorts distinguishes menu, region and tools",FeatureSearch.find("shorts",false,java.util.Map.of()).size()==3);
    check("Enabled only filters individual options", FeatureSearch.find("shorts",true,
            java.util.Map.of(Config.K_GALLERY_AI_MENU,true)).size()==1
            && FeatureSearch.find("shorts",true,java.util.Map.of()).isEmpty());
    check("Search matches aliases and reversed words",FeatureSearch.find("pill",false,java.util.Map.of()).get(0).group==AppTopic.GEMINI
            && FeatureSearch.find("enhancer zoom",false,java.util.Map.of()).get(0).key.equals(Config.K_GALLERY_ZOOM_ENHANCER));
    check("Search excludes credentials",FeatureSearch.find("notasearchterm",false,java.util.Map.of("token","notasearchterm")).isEmpty());
    check("Enabled only includes defaults and ignores actions", FeatureSearch.find("",true,java.util.Map.of()).stream().allMatch(it->it.key!=null)
            && FeatureSearch.find("edge glow",true,java.util.Map.of()).size()==1);
    check("Four tour demos are bundled",java.util.List.of("setup","scope","switch","search").stream().allMatch(
            name -> java.nio.file.Files.isRegularFile(java.nio.file.Path.of("app/src/full/res/drawable-nodpi/tour_"+name+".gif"))));
    check("BakaSU and ReSukiSU share a package but keep separate names",
        RootManager.displayName(RootManager.BAKA,"BakaSU").equals("BakaSU")
        && RootManager.displayName(RootManager.BAKA,"ReSukiSU").equals("ReSukiSU")
        && !RestartHelper.isSafePackageToStop(RootManager.BAKA));
    check("Bixby separates timeout, launch failure, exit and verified root",
        RootLogBridge.probeIssue(-2,List.of()).contains("timed out")
        && RootLogBridge.probeIssue(-1,List.of()).contains("start su")
        && RootLogBridge.probeIssue(1,List.of("0")).contains("code 1")
        && RootLogBridge.probeIssue(0,List.of("10001"))!=null
        && RootLogBridge.probeIssue(0,List.of("0"))==null);
    String branded = "OneUi-Pro-v4.7.7.apk";
    String download = Config.ALLOWED_RELEASE_PREFIX + "download/v4.7.7/";
    var files = new org.json.JSONArray();
    for (String file : List.of("oneuimodule2-v4.7.7.apk", branded)) {
      files.put(new org.json.JSONObject().put("name",file).put("browser_download_url",download+file));
    }
    var brandedRelease = new org.json.JSONObject().put("tag_name","v4.7.7").put("assets",files);
    check("Prefer OneUi Pro APK over legacy compatibility copy",
        (download+branded).equals(UpdateChecker.parseReleaseJson(brandedRelease.toString()).apkDownloadUrl));
    check("OneUi Pro is the launcher name with a separate description",
        java.nio.file.Files.readString(java.nio.file.Path.of("app/res/values/strings.xml")).contains("app_label\">OneUi Pro<")
        && java.nio.file.Files.readString(java.nio.file.Path.of("app/src/full/AndroidManifest.xml")).contains("android:value=\"Hidden Features unlocker\""));
    var hiddenLabs = GalaxyLabsOverlapHelper.inspect(true,null,false,"");
    var offLabs = GalaxyLabsOverlapHelper.inspect(true,java.util.Map.of("enabled",false),false,"");
    for (String key : GalaxyLabsOverlapHelper.MONITORED_KEYS) {
      check("Module status distinguishes unknown, disabled and selected for "+key,
          hiddenLabs.setting(key).startsWith("Unknown") && offLabs.setting(key).contains("off")
          && !GalaxyLabsOverlapHelper.featureName(key).equals(key)
          && GalaxyLabsOverlapHelper.inspect(true,java.util.Map.of(key,true),false,"").setting(key).equals("Selected"));
    }
    check("Wallpaper evidence is separate from private switches",
        GalaxyLabsOverlapHelper.inspect(true,null,true,"").setting("dressroom.s27wallpapers").contains("overlay"));
    var frames = java.util.List.of("A","B","C","D","E");
    check("Gemini can only reorder the selected photos",ShortPlanner.arrange(frames,"[5,2,1,3,4]").equals(java.util.List.of("E","B","A","C","D")));
    for (String invalid : new String[]{"[1,2,3,4,4]","[1,2,3,4,6]","[1,2,3,4]","[1,2,3,4,0]","[1,2,3,4,4.5]"}) {
      boolean denied=false;
      try { ShortPlanner.arrange(frames,invalid); } catch (Exception expected) { denied=true; }
      check("Reject unusable Gemini ordering "+invalid,denied);
    }
    String starter="/data/app/~~sample==/moe.shizuku.privileged.api-example==/lib/arm64/libshizuku.so";
    check("Shizuku startup accepts only the installed ARM64 manager path",RestartHelper.validStarter(starter)
        && !RestartHelper.validStarter(starter+"; echo invalid") && !RestartHelper.validStarter(null)
        && !RestartHelper.validStarter(starter.replace("moe.shizuku","other"))
        && !RestartHelper.validStarter(starter.replace("~~sample==","..")));
    check("Only a successful numeric root identity qualifies", RestartHelper.verifiedRoot("0\n")
        && RestartHelper.verifiedRoot("notice\n0\n") && !RestartHelper.verifiedRoot("10000")
        && !RestartHelper.verifiedRoot(null) && !RestartHelper.verifiedRoot("failed"));
    check("Differentiate missing su and a timeout", RestartHelper.rootFailure("unavailable").contains("start su")
        && RestartHelper.rootFailure("timeout").contains("timed out"));
    check("manual prompts are restricted to the selected service",
        ManualPrompt.endpoint("gemini", "gemini-flash-latest").endsWith(":generateContent")
        && ManualPrompt.endpoint("claude", "claude-haiku-4-5").equals("https://api.anthropic.com/v1/messages")
        && ManualPrompt.endpoint("custom", "x") == null && ManualPrompt.endpoint("gemini", "../escape") == null);
    check("manual prompts read final output from each provider",
        ManualPrompt.parse("gemini", "{'candidates':[{'content':{'parts':[{'thought':true,'text':'omit'},{'text':'OK'}]}}]}").equals("OK")
        && ManualPrompt.parse("claude", "{'content':[{'text':'OK'}]}").equals("OK")
        && ManualPrompt.parse("openai", "{'output':[{'type':'message','content':[{'text':'OK'}]}]}").equals("OK"));
    check("studio action contrast meets 4.5 to 1 in light and dark mode",
        SeslDesignHelper.contrastRatio(0xFFFFFFFF, 0xFF242426) >= 4.5
        && SeslDesignHelper.contrastRatio(0xFF000000, 0xFFF1F1F3) >= 4.5);
    check("window: floating bar includes bottom safe area exactly once",
        WindowPolicy.clearance(72, 264, false) == 264);
    check("window: drawer and subpages respect system navigation",
        WindowPolicy.clearance(86, 0, false) == 86);
    check("window: IME already taken out by host", WindowPolicy.clearance(86, 264, true) == 0);
    check("window: compact headers on folds, short windows and larger fonts",
        WindowPolicy.compactHeader(740, 800, 1f) && WindowPolicy.compactHeader(340, 490, 1f)
        && WindowPolicy.compactHeader(360, 840, 1.5f) && !WindowPolicy.compactHeader(390, 830, 1f));
    check("window: labels fit phone, narrow or enlarged tabs use named icons",
        WindowPolicy.showLabels(360, 4, 1f) && !WindowPolicy.showLabels(248, 4, 1f)
        && !WindowPolicy.showLabels(330, 4, 1.6f));
    check("window: cover and portrait phones keep bottom navigation",
        !WindowPolicy.useSideNavigation(320, 780) && !WindowPolicy.useSideNavigation(412, 915)
        && !WindowPolicy.useSideNavigation(540, 720));
    check("window: landscape frees height with an icon rail",
        WindowPolicy.useSideNavigation(844, 390) && !WindowPolicy.persistentDrawer(844, 390, 1f)
        && !WindowPolicy.useSideNavigation(640, 320));
    check("window: open Fold shows labels if details have enough space",
        WindowPolicy.useSideNavigation(600, 710) && !WindowPolicy.persistentDrawer(600, 710, 1f)
        && WindowPolicy.persistentDrawer(690, 800, 1f) && !WindowPolicy.persistentDrawer(690, 800, 1.5f)
        && WindowPolicy.persistentDrawer(900, 720, 1.5f));
    check("window: drawer maintains legibility and leaves room on tablets",
        WindowPolicy.drawerWidthDp(600, 1f) == 228 && WindowPolicy.drawerWidthDp(600, 1.5f) == 256
        && WindowPolicy.drawerWidthDp(1400, 1.5f) == 300);
    check("window: actions fit the pane including the gap, otherwise stack",
        WindowPolicy.inlineControls(368, 180, 180, 8) && !WindowPolicy.inlineControls(367, 180, 180, 8)
        && !WindowPolicy.inlineControls(0, 0, 0, 0));
    check("feature finder: Shorts and Galaxy Labs lead to Gallery",
        AppTopic.GALLERY.matches("  SHORTS ",false,false)
        && AppTopic.GALLERY.matches("labs galaxy",false,false)
        && !AppTopic.GEMINI.matches("shorts",false,true));
    check("feature finder: Headline and pill lead to Gemini Live",
        AppTopic.GEMINI.matches("Pill",false,false)
        && AppTopic.GEMINI.matches("GOOGLE-headline",false,true)
        && !AppTopic.GALLERY.matches("Gemini Live",false,false));
    check("feature finder: filter respects saved choices independent of runtime state",
        AppTopic.GALLERY.matches("",true,true) && !AppTopic.GALLERY.matches("",true,false)
        && !AppTopic.GALLERY.matches("shorts",true,false)
        && !AppTopic.GALLERY.matches("health",true,true));
    check("feature finder: words can be entered out of order",
        AppTopic.WRITING.matches("recorder voice",true,true)
        && AppTopic.CALLS.matches("live translate",false,false)
        && AppTopic.CALLS.matches("call assist",false,true)
        && AppTopic.OTHER.matches("lock good",false,false)
        && AppTopic.OTHER.matches("smart view",false,true));
    check("feature finder: clear shows every entry and unknown queries hide all entries",
        java.util.Arrays.stream(AppTopic.values()).allMatch(t ->
             t.matches("  ",false,false) && t.matches(t.title,false,false)
             && !t.matches("unknownfeature",false,true)));
    check("app list: disabled module keeps selections paused",
        "Paused".equals(AppReadiness.feature(true, true, false)));
    check("app list: off is different from unavailable",
        "Off".equals(AppReadiness.feature(true, false, true))
        && "Unavailable".equals(AppReadiness.feature(false, false, true)));
    check("Gallery: missing editor overrides an enabled switch",
        AppReadiness.gallery(true,false,true,true,true,true).contains("unavailable"));
    check("Gallery: both groups must be selected",
        AppReadiness.gallery(true,true,true,false,true,true).startsWith("Check")
        && AppReadiness.gallery(true,true,true,true,false,true).startsWith("Check"));
    check("Gallery: editor group alone does not imply Photo Assist",
        AppReadiness.gallery(true,true,false,true,true,true).endsWith("off"));
    check("Gallery: check master state",
        AppReadiness.gallery(true,true,true,true,true,false).endsWith("paused")
        && AppReadiness.gallery(true,true,true,true,true,true).endsWith("on"));
    check("Gallery summary names the two extra menus independently",
        AppReadiness.galleryButtons("Photo Assist on",false,false).equals("Photo Assist on · Gen video off · Shorts off")
        && AppReadiness.galleryButtons("Photo Assist on",true,false).endsWith("Gen video on · Shorts off")
        && AppReadiness.galleryButtons("Photo Assist on",false,true).endsWith("Gen video off · Shorts on"));
    check("Gallery summary prioritises missing apps",
        AppReadiness.galleryButtons("Photo Editor unavailable",true,true).equals("Photo Editor unavailable"));
    java.util.Map<String,String> gateProfile = java.util.Map.of("value","false","supported-mode","video,pro_video",
            "super-vdis","true","hdr","true");
    java.util.Map<String,String> pro24 = java.util.Map.of("value","true","supported-mode","pro_video","hdr","true");
    java.util.Map<?,?> enabledGate = CameraVideoOptions.profile(CameraVideoOptions.GATE,gateProfile,true,false);
    check("Camera modes apply to the main Samsung Camera process only",
        CameraVideoOptions.mainProcess(BetaSupport.CAMERA,BetaSupport.CAMERA)
        && !CameraVideoOptions.mainProcess(BetaSupport.CAMERA,BetaSupport.CAMERA + ":service")
        && !CameraVideoOptions.mainProcess("other","other") && !CameraVideoOptions.mainProcess(null,null));
    check("Open Gate only enables rear 4:3 video without changing the original profile",
        "true".equals(enabledGate.get("value")) && "video,pro_video".equals(enabledGate.get("supported-mode"))
        && "false".equals(enabledGate.get("super-vdis")) && "true".equals(enabledGate.get("hdr"))
        && "false".equals(gateProfile.get("value")) && "true".equals(gateProfile.get("super-vdis")));
    check("Open Gate leaves existing or missing profiles alone",
        CameraVideoOptions.profile(CameraVideoOptions.GATE, enabledGate, true, false) == enabledGate
        && CameraVideoOptions.profile(CameraVideoOptions.GATE,null,true,false) == null
        && CameraVideoOptions.profile(CameraVideoOptions.GATE,pro24,true,true) == pro24
        && CameraVideoOptions.profile(CameraVideoOptions.GATE,gateProfile,false,true)==gateProfile);
    check("Rear portrait opt-in preserves Pro video and never changes front or 60 fps modes",
        CameraVideoOptions.profile(CameraVideoOptions.FHD,pro24,true,false) == pro24
        && CameraVideoOptions.profile(CameraVideoOptions.FHD.replace("BACK","FRONT"),pro24,true,true) == pro24
        && CameraVideoOptions.profile(CameraVideoOptions.FHD.replace("24FPS","60FPS"),pro24,true,true) == pro24
        && CameraVideoOptions.profile(CameraVideoOptions.UHD,gateProfile,true,true) == gateProfile);
    java.util.Map<String,String> standardVideo = java.util.Map.of("value","true","supported-mode","video,pro_video,dual_recording");
    for (String key : new String[]{CameraVideoOptions.FHD30, CameraVideoOptions.UHD30}) {
        java.util.Map<?,?> result = CameraVideoOptions.profile(key, standardVideo, false, true);
        check("Portrait picker keeps 30 fps and all existing modes " + key,
            "video,pro_video,dual_recording,portrait_video".equals(result.get("supported-mode"))
            && "video,pro_video,dual_recording".equals(standardVideo.get("supported-mode"))
            && CameraVideoOptions.profile(key,result,true,true) == result
            && CameraVideoOptions.profile(key,standardVideo,true,false) == standardVideo
            && CameraVideoOptions.profile(key,pro24,true,true) == pro24
            && CameraVideoOptions.profile(key,gateProfile,true,true) == gateProfile);
    }
    for (String key : new String[]{CameraVideoOptions.FHD, CameraVideoOptions.UHD}) {
        java.util.Map<?,?> result = CameraVideoOptions.profile(key, pro24, false, true);
        check("Portrait 24 fps is independent and idempotent " + key,
                "pro_video,portrait_video".equals(result.get("supported-mode"))
                && "pro_video".equals(pro24.get("supported-mode")) && "true".equals(result.get("hdr"))
                && CameraVideoOptions.profile(key,result,true,true)==result);
    }
    for (String cameraLabel : new String[]{"Enable ProScan", "Open Gate", "24 fps in Portrait video",
            "Cinematic look in Portrait video"}) {
        java.util.List<FeatureSearch> cameraHits = FeatureSearch.find(cameraLabel, false, java.util.Collections.emptyMap());
        check("Camera search opens exact switch " + cameraLabel, !cameraHits.isEmpty()
                && cameraHits.get(0).group == AppTopic.CAMERA && cameraLabel.equals(cameraHits.get(0).title));
    }
    check("Camera search keeps previous terms and finds independent frame rate",
        FeatureSearch.find("pro scan", false, java.util.Collections.emptyMap()).get(0).group == AppTopic.CAMERA
        && Config.K_PORTRAIT_24.equals(FeatureSearch.find("24fps", false, java.util.Collections.emptyMap()).get(0).key)
        && FeatureSearch.find("open gate", true, java.util.Collections.singletonMap(Config.K_CAMERA_OPEN_GATE, true))
                .get(0).group == AppTopic.CAMERA);
    check("Gallery search routes to the correct nested page",
        FeatureSearch.GALLERY_MORE.equals(zoomHits.get(0).section)
        && FeatureSearch.GALLERY_HELP.equals(FeatureSearch.find("recompose",false,java.util.Collections.emptyMap()).get(0).section));
    check("Gallery search keeps the original Shorts label working",
        FeatureSearch.find("Gallery selection menu",false,java.util.Collections.emptyMap()).get(0).title.equals("Shorts button"));
    check("Shorts: check missing Studio and Galaxy Labs separately",
        AppReadiness.shorts(true,false,true).contains("Studio")
        && AppReadiness.shorts(true,true,false).contains("Galaxy Labs"));
    check("Shorts: installed apps alone cannot prove a switch is on",
        AppReadiness.shorts(true,true,true).contains("cannot verify"));
    check("Shorts points to the public AI hub or explains a missing Story Service",
        AppReadiness.shortsSettings(true).contains("Galaxy AI")
        && AppReadiness.shortsSettings(false).contains("Story Service"));
    check("Gen video distinguishes missing editor, inaccessible page and service readiness",
        AppReadiness.genVideo(false,false).contains("Photo Editor")
        && AppReadiness.genVideo(false,true).contains("Photo Editor")
        && AppReadiness.genVideo(true,false).contains("no accessible")
        && AppReadiness.genVideo(true,true).contains("depends"));
    check("Gallery search finds Gen video and Recompose without altering the Selected filter",
        AppTopic.GALLERY.matches("gen video",false,false)
        && AppTopic.GALLERY.matches("GenVideo",true,true)
        && AppTopic.GALLERY.matches("recompose",false,false)
        && !AppTopic.GALLERY.matches("gen video",true,false));
    check("Headline: persisted option is independent of hook",
        AppReadiness.headline(true,true,true,false).equals("Headline enabled"));
    check("Headline: do not equate requested hook with a Live session",
        AppReadiness.headline(true,true,false,true).equals("Hook selected")
        && AppReadiness.headline(true,false,true,true).contains("Google app"));
    check("Expert RAW: the camera guide is not a cross-device version floor",
        !CompatChecker.belowRecommendation("6.0.03.13", "Galaxy Store for your model"));
    String src = "Your parcel RR123456785GB arrives 13:00. Track https://www.royalmail.com/track/RR123456785GB code 482913";
    List<Suggestion> r = GemmaRuntime.parse("```json\n{\"suggestions\":[{\"type\":\"parcel\",\"label\":\"Track parcel\",\"payload\":\"https://www.royalmail.com/track/RR123456785GB\"},{\"type\":\"otp\",\"label\":\"Copy\",\"payload\":\"482913\"}]}\n```", "com.royalmail.app", src);
    check("valid fenced JSON -> 2 suggestions", r != null && r.size()==2 && r.get(0).actionKind.equals("view_url") && r.get(1).actionData.equals("482913"));
    check("garbage -> null", GemmaRuntime.parse("sure! here you go", "p", src) == null);
    check("hallucinated OTP rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"otp\",\"label\":\"x\",\"payload\":\"999999\"}]}", "p", src).isEmpty());
    check("hallucinated URL rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"parcel\",\"label\":\"x\",\"payload\":\"https://evil.example/x\"}]}", "p", src).isEmpty());
    check("unknown type dropped", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"pay\",\"label\":\"x\",\"payload\":\"y\"}]}", "p", src).isEmpty());
    check("empty list ok", GemmaRuntime.parse("{\"suggestions\":[]}", "p", src).isEmpty());
    String rsrc = "Don't forget to renew the car tax by Friday";
    check("max two", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"reminder\",\"label\":\"a\",\"payload\":\"a\"},{\"type\":\"reminder\",\"label\":\"b\",\"payload\":\"b\"},{\"type\":\"reminder\",\"label\":\"c\",\"payload\":\"c\"}]}", "p", rsrc).size()==2);
    check("reminder without cue rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"reminder\",\"label\":\"a\",\"payload\":\"a\"}]}", "p", "Hey how are you").isEmpty());
    // v2.5: screenshot -> Maps must never happen
    String shot = "View Screenshot\nTap here to see your screenshot";
    check("gemma navigate on screenshot rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"navigate\",\"label\":\"Open Maps\",\"payload\":\"View Screenshot\"}]}", "com.samsung.android.app.smartcapture", shot).isEmpty());
    check("rules: screenshot gives nothing", SuggestionRules.fromNotification("com.samsung.android.app.smartcapture", "View Screenshot", "Tap here to see your screenshot").isEmpty());
    check("noise: smartcapture skipped", SuggestionsConfig.isSystemNoise("com.samsung.android.app.smartcapture", null, "View Screenshot", "Tap here to see your screenshot", false));
    check("noise: screenshot text skipped in any app", SuggestionsConfig.isSystemNoise("com.example.app", null, "Screenshot saved", "Tap here to see your screenshot", false));
    check("noise: systemui skipped", SuggestionsConfig.isSystemNoise("com.android.systemui", null, "x", "y", false));
    check("noise: own package skipped", SuggestionsConfig.isSystemNoise("uk.localresearch.oneuimodule2", null, "x", "y", false));
    check("noise: WhatsApp chat not skipped", !SuggestionsConfig.isSystemNoise("com.whatsapp", "msg", "Lisa Jayne", "Hey!", true));
    check("navigate w/o address rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"navigate\",\"label\":\"Maps\",\"payload\":\"the pub\"}]}", "p", "See you at the pub later").isEmpty());
    String addr = "Party at 14 Market Street, Leeds LS1 6DT on Saturday";
    List<Suggestion> nav = GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"navigate\",\"label\":\"Directions\",\"payload\":\"14 Market Street, Leeds LS1 6DT\"}]}", "p", addr);
    check("navigate with real address accepted", nav != null && nav.size()==1);
    check("navigate payload not in source rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"navigate\",\"label\":\"Directions\",\"payload\":\"1 High Street, York YO1 7HU\"}]}", "p", addr).isEmpty());
    check("rules: real address -> navigate", SuggestionRules.fromNotification("com.whatsapp", "Sam", addr).stream().anyMatch(s -> s.type.equals("navigate")));
    check("rules: no Maps for plain chat", SuggestionRules.fromNotification("com.whatsapp", "Lisa Jayne", "Hey! You around later?").stream().noneMatch(s -> s.type.equals("navigate")));
    check("calendar without time cue rejected", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"calendar\",\"label\":\"Add\",\"payload\":\"Meeting\"}]}", "p", "Let's meet up").isEmpty());
    check("reply type no longer accepted as action", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"reply\",\"label\":\"Reply\",\"payload\":\"Hey!\"}]}", "p", "Hey").isEmpty());
    // v2.5: reply parsing
    String ctx = "Lisa Jayne\nHey! Are we still on for Saturday at 7?";
    List<String> rp = GemmaRuntime.parseReplies("{\"replies\":[\"Yes, still on! Can't wait\",\"Definitely, where are we meeting?\",\"Yep, see you then\"]}", ctx, "Hey! Are we still on for Saturday at 7?");
    check("3 replies parsed", rp != null && rp.size()==3);
    check("fenced replies parsed", GemmaRuntime.parseReplies("```json\n{\"replies\":[\"Sounds good\",\"Go on then\"]}\n```", ctx, "x").size()==2);
    check("bare array accepted", GemmaRuntime.parseReplies("[\"Lovely\",\"Ha, brilliant\"]", ctx, "x").size()==2);
    check("garbage replies -> null", GemmaRuntime.parseReplies("Sure, here are some ideas", ctx, "x") == null);
    check("max 3 replies", GemmaRuntime.parseReplies("{\"replies\":[\"a1\",\"b2\",\"c3\",\"d4\"]}", ctx, "x").size()==3);
    check("invented number rejected", GemmaRuntime.parseReplies("{\"replies\":[\"Call me on 07700900123\",\"Sure\"]}", ctx, "x").equals(java.util.Arrays.asList("Sure")));
    check("invented URL rejected", GemmaRuntime.parseReplies("{\"replies\":[\"Book here www.example.com\",\"Nice\"]}", ctx, "x").equals(java.util.Arrays.asList("Nice")));
    check("AI talk rejected", GemmaRuntime.parseReplies("{\"replies\":[\"As an AI I can't\",\"Okay!\"]}", ctx, "x").equals(java.util.Arrays.asList("Okay!")));
    check("duplicates removed", GemmaRuntime.parseReplies("{\"replies\":[\"See you then!\",\"see you then\",\"Cool\"]}", ctx, "x").size()==2);
    check("echo of incoming rejected", GemmaRuntime.parseReplies("{\"replies\":[\"Hey!\",\"Hiya!\"]}", "Hey!", "Hey!").equals(java.util.Arrays.asList("Hiya!")));
    check("too long rejected", GemmaRuntime.parseReplies("{\"replies\":[\"" + "x".repeat(200) + "\"]}", ctx, "x") == null);
    check("non-string items ignored", GemmaRuntime.parseReplies("{\"replies\":[1, null, \"Yeah go on\"]}", ctx, "x").size()==1);
    check("emoji-only reply allowed", GemmaRuntime.parseReplies("{\"replies\":[\"\ud83d\ude02\"]}", ctx, "x") != null);
    // v2.6: reply send routing (the 21:41 failure) and the System UI bridge
    check("send: REPLY action with free-form input chosen", ReplyTarget.chooseAction(new int[]{0,1,0}, new boolean[]{false,true,false}, new boolean[]{false,false,false}) == 1);
    check("send: contextual (system smart) action never chosen", ReplyTarget.chooseAction(new int[]{1,0}, new boolean[]{true,true}, new boolean[]{true,false}) == 1);
    check("send: non-semantic free-form fallback", ReplyTarget.chooseAction(new int[]{0,0}, new boolean[]{false,true}, new boolean[]{false,false}) == 1);
    check("send: no reply action -> -1", ReplyTarget.chooseAction(new int[]{0,2}, new boolean[]{false,false}, new boolean[]{false,false}) == -1);
    check("send: REPLY preferred over earlier free-form", ReplyTarget.chooseAction(new int[]{0,1}, new boolean[]{true,true}, new boolean[]{false,false}) == 1);
    check("send: fresh listener PI preferred", ReplyTarget.pick(true, true) == ReplyTarget.Source.FRESH_FROM_LISTENER);
    check("send: original in-memory PI next", ReplyTarget.pick(false, true) == ReplyTarget.Source.ORIGINAL_IN_MEMORY);
    check("send: nothing -> NONE (copy fallback)", ReplyTarget.pick(false, false) == ReplyTarget.Source.NONE);
    check("send: confirmed only after notification changes", ReplyTarget.confirmed(1500L, 1000) && !ReplyTarget.confirmed(900L, 1000) && !ReplyTarget.confirmed(null, 1000));
    check("bridge: WhatsApp key valid", SysUiPayload.validKey("0|com.whatsapp|1|/zOTq0nUXMvvMmFjWfwK9wwuoUTKsHLK0dAEApYs5Uc=|10517"));
    check("bridge: own package key rejected", !SysUiPayload.validKey("0|uk.localresearch.oneuimodule2|8000|null|10631"));
    check("bridge: junk key rejected", !SysUiPayload.validKey("hello") && !SysUiPayload.validKey(null) && !SysUiPayload.validKey("x|com.a|1|t"));
    check("bridge: states", SysUiPayload.validState("thinking") && SysUiPayload.validState("ready") && SysUiPayload.validState("clear") && !SysUiPayload.validState("send"));
    java.util.List<String> cl = SysUiPayload.clean(new String[]{" Yep, all done! ", "yep, all done!", null, "", "Line\nbreak", "x".repeat(141), "Yeah, did them all. What are you up to now?", "fourth"});
    check("bridge: clean dedupes, trims, max 3, drops long", cl.equals(java.util.Arrays.asList("Yep, all done!", "Line break", "Yeah, did them all. What are you up to now?")));
    check("bridge: pills shortest first", SysUiPayload.forPills(java.util.Arrays.asList("ccc ccc", "a", "bb")).equals(java.util.Arrays.asList("a", "bb", "ccc ccc")));
    check("bridge: nudge status thinking=1 ready=2", SysUiPayload.nudgeStatusFor("thinking") == 1 && SysUiPayload.nudgeStatusFor("ready") == 2);
    check("bridge: expiry", SysUiPayload.expired(1000, 1001) && !SysUiPayload.expired(1000, 1000));
    // v2.8: only real conversations get replies (the 22:19 "Liked by Lisajayne" X alert)
    check("gate: X 'Liked by Lisajayne' (MessagingStyle + Reply) rejected", !ConversationGate.isConversation(true, false, true, false, "Liked by Lisajayne", "", "Lisajayne liked your post", 1));
    check("gate: like alert reason is alert-title", "alert-title".equals(ConversationGate.conversationReason(true, false, true, false, "Liked by Aaron | \ud83d\udc7e", null, "x", 1)));
    check("gate: 'Reposted by' rejected", ConversationGate.isEngagementAlert("Reposted by Frank", null, "", 1));
    check("gate: 'X and 3 others liked your post' rejected", ConversationGate.isEngagementAlert("Aaron and 3 others liked your post", null, "", 0));
    check("gate: follow alert rejected", ConversationGate.isEngagementAlert("New follower", null, "Frank followed you", 1) && ConversationGate.isEngagementAlert("X", null, "Frank started following you", 1));
    check("gate: body-only like rejected", ConversationGate.isEngagementAlert("X", null, "TechByJoe liked your reply", 1));
    check("gate: summary / digest rejected", ConversationGate.isEngagementAlert("3 new messages", null, "", 0) && ConversationGate.isEngagementAlert("Your daily digest", null, "", 0) && ConversationGate.isEngagementAlert("Weekly summary", null, "", 0));
    check("gate: group summary notification rejected", "summary".equals(ConversationGate.conversationReason(true, true, true, true, "Lisa Jayne", null, "Hey", 1)));
    check("gate: WhatsApp chat with RemoteInput accepted", ConversationGate.isConversation(true, true, true, false, "Lisa Jayne", null, "Hey darling do you want a cuppa? X", 1));
    check("gate: X reply notification still accepted", ConversationGate.isConversation(true, false, true, false, "\u2068Aaron | \ud83d\udc7e\u2069 replied", null, "Nice one, what phone is that?", 1));
    check("gate: CATEGORY_MESSAGE + reply (no MessagingStyle) accepted", ConversationGate.isConversation(false, true, true, false, "Sam", null, "On my way", 0));
    check("gate: MessagingStyle without reply action rejected", "no-reply-action".equals(ConversationGate.conversationReason(true, true, false, false, "Sam", null, "On my way", 1)));
    check("gate: plain notification with reply action but not a chat rejected", "not-chat".equals(ConversationGate.conversationReason(false, false, true, false, "Sam", null, "hi", 0)));
    check("gate: chat mentioning likes in later message not blocked", ConversationGate.isConversation(true, true, true, false, "Lisa Jayne", null, "ok\nshe liked your post lol", 3));
    check("gate: chat about a summary in the body not blocked", ConversationGate.isConversation(true, true, true, false, "Lisa Jayne", null, "Send me the summary later", 1));
    // v2.8: missed 22:22 WhatsApp - a fresh post is never treated as 'I already replied'
    check("self-last: update of a live notification skipped", ConversationGate.skipSelfLast(true, true));
    check("self-last: fresh post not skipped", !ConversationGate.skipSelfLast(true, false));
    check("self-last: incoming last never skipped", !ConversationGate.skipSelfLast(false, true));
    // v2.8: System UI hooks bail out everywhere except System UI's main process
    check("hook: com.android.systemui main process", ConversationGate.isSystemUiProcess("com.android.systemui", "com.android.systemui"));
    check("hook: processName null still ok in System UI", ConversationGate.isSystemUiProcess("com.android.systemui", null));
    check("hook: Good Lock bails", !ConversationGate.isSystemUiProcess("com.samsung.android.goodlock", "com.samsung.android.goodlock"));
    check("hook: Lockstar bails", !ConversationGate.isSystemUiProcess("com.samsung.systemui.lockstar", "com.samsung.systemui.lockstar"));
    check("hook: own app bails", !ConversationGate.isSystemUiProcess("uk.localresearch.oneuimodule2", "uk.localresearch.oneuimodule2"));
    check("hook: System UI side processes bail", !ConversationGate.isSystemUiProcess("com.android.systemui", "com.android.systemui:screenshot") && !ConversationGate.isSystemUiProcess("com.android.systemui", "com.android.systemui:edgelighting"));
    // v2.9: calendar / reminder / alarm notifications (Sam's 09:00 "Take pill 1mg Sam 0.5" cards)
    String dose = "Take pill 1mg Sam 0.5";
    check("cal: Samsung Calendar is a calendar source", CalendarGate.isCalendarSource("com.samsung.android.calendar", null));
    check("cal: Google Calendar, Reminder, Tasks, clock are sources", CalendarGate.isCalendarSource("com.google.android.calendar", null) && CalendarGate.isCalendarSource("com.samsung.android.app.reminder", null) && CalendarGate.isCalendarSource("com.google.android.apps.tasks", null) && CalendarGate.isCalendarSource("com.sec.android.app.clockpackage", null) && CalendarGate.isCalendarSource("com.google.android.deskclock", null));
    check("cal: category event/reminder/alarm from any app", "category-event".equals(CalendarGate.sourceReason("com.example", "event")) && CalendarGate.isCalendarSource("com.example", "reminder") && CalendarGate.isCalendarSource("com.example", "alarm"));
    check("cal: Outlook calendar skipped, Outlook mail kept", CalendarGate.isCalendarSource("com.microsoft.office.outlook", "event") && CalendarGate.isCalendarSource("com.microsoft.office.outlook", null) && !CalendarGate.isCalendarSource("com.microsoft.office.outlook", "email"));
    check("cal: WhatsApp message is not a calendar source", !CalendarGate.isCalendarSource("com.whatsapp", "msg"));
    check("cal: dose title gives NO suggestion", CalendarGate.usefulActions("com.samsung.android.calendar", dose, "Tomorrow", 540).isEmpty());
    check("cal: dose title gives NO suggestion even with a time", CalendarGate.usefulActions("com.samsung.android.calendar", dose, "09:30", 540).isEmpty());
    check("cal: dose title has no person", CalendarGate.person(dose, "Tomorrow") == null);
    check("rules: no Add to calendar for calendar app", SuggestionRules.fromNotification("com.samsung.android.calendar", dose, "Tomorrow").isEmpty());
    check("rules: no Add to calendar for calendar app meeting", SuggestionRules.fromNotification("com.google.android.calendar", "Team meeting", "Tomorrow 10:00").isEmpty());
    check("gemma: calendar action from calendar app dropped", GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"calendar\",\"label\":\"Add event\",\"payload\":\"Take pill 1mg Sam 0.5\"}]}", "com.samsung.android.calendar", dose + " Tomorrow at 10:00").isEmpty());
    check("cal: plain event (no person, no place) gives nothing", CalendarGate.usefulActions("com.samsung.android.calendar", "Bin day", "Tomorrow", 540).isEmpty());
    check("cal: 'Team meeting' gives nothing", CalendarGate.usefulActions("com.samsung.android.calendar", "Team meeting", "10:00", 540).isEmpty());
    java.util.List<Suggestion> meet = CalendarGate.usefulActions("com.samsung.android.calendar", "Meet Lisa", "18:00 - 19:00", 1020);
    check("cal: 'Meet Lisa' -> Message Lisa: running late + Remind Lisa", meet.size()==2 && meet.get(0).actionLabel.equals("Message Lisa: running late") && meet.get(1).actionLabel.equals("Remind Lisa") && meet.get(0).actionKind.equals("share"));
    check("cal: Remind text carries title and time", meet.get(1).actionData.equals("Just a reminder: Meet Lisa at 18:00"));
    java.util.List<Suggestion> mum = CalendarGate.usefulActions("com.samsung.android.calendar", "Call Mum", "Today", 600);
    check("cal: 'Call Mum' -> one message action", mum.size()==1 && mum.get(0).actionLabel.startsWith("Message Mum"));
    check("cal: 'Dinner with Josh' -> person Josh", "Josh".equals(CalendarGate.person("Dinner with Josh", "")) && CalendarGate.usefulActions("com.google.android.calendar", "Dinner with Josh", "19:30", 600).size()==2);
    check("cal: 'Meeting with Team' is not a person", CalendarGate.person("Meeting with Team", "") == null);
    check("cal: max two actions even with a place", CalendarGate.usefulActions("com.samsung.android.calendar", "Meet Lisa", "in 15 minutes\n14 Market Street, Leeds LS1 6DT", 600).size()==2);
    java.util.List<Suggestion> calNav = CalendarGate.usefulActions("com.samsung.android.calendar", "Dentist", "10:30 - 11:00 · Location: Smile Dental, Park Road", 600);
    check("cal: event starting soon with location -> Navigate", calNav.size()==1 && calNav.get(0).actionKind.equals("navigate") && calNav.get(0).actionData.startsWith("Smile Dental"));
    check("cal: location but not soon -> nothing", CalendarGate.usefulActions("com.samsung.android.calendar", "Dentist", "15:30 - 16:00 · Location: Smile Dental", 600).isEmpty());
    check("cal: location tomorrow -> nothing", CalendarGate.usefulActions("com.samsung.android.calendar", "Dentist", "Tomorrow 10:30 · Location: Smile Dental", 600).isEmpty());
    check("cal: soon but online meeting link is not a place", CalendarGate.usefulActions("com.samsung.android.calendar", "Standup", "in 10 minutes · Location: https://zoom.us/j/1", 600).isEmpty());
    check("cal: never an add-event action from useful list", CalendarGate.usefulActions("com.samsung.android.calendar", "Meet Lisa", "18:00", 1020).stream().noneMatch(CalendarGate::isAddEvent));
    // v2.9: identical cards are deduped
    CardDedupe.clear();
    java.util.List<Suggestion> one = java.util.Arrays.asList(new Suggestion("calendar", "Add to calendar", "b", "Add event", "calendar", dose + "\nTomorrow", "com.samsung.android.calendar", "k"));
    java.util.List<Suggestion> same = java.util.Arrays.asList(new Suggestion("calendar", "Add to calendar", "b2", "Add event", "calendar", dose + "\n  Tomorrow", "com.samsung.android.calendar", "k2"));
    String s1 = CardDedupe.signature("com.samsung.android.calendar", one), s2 = CardDedupe.signature("com.samsung.android.calendar", same);
    check("dedupe: identical content -> same signature", s1.equals(s2));
    check("dedupe: first card shown", CardDedupe.duplicateOf(s1, 100, 1000) == -1);
    check("dedupe: second identical card (other id) suppressed", CardDedupe.duplicateOf(s2, 200, 2000) == 100);
    check("dedupe: same card updating itself allowed", CardDedupe.duplicateOf(s1, 100, 3000) == -1);
    check("dedupe: after expiry shown again", CardDedupe.duplicateOf(s2, 200, 3000 + CardDedupe.TTL_MS + 1) == -1);
    CardDedupe.forget(200);
    check("dedupe: after dismiss shown again", CardDedupe.duplicateOf(s1, 300, 4000 + CardDedupe.TTL_MS) == -1);
    check("dedupe: different content not suppressed", CardDedupe.duplicateOf(CardDedupe.signature("com.x", meet), 400, 5000 + CardDedupe.TTL_MS) == -1);
    check("prompt has fields", GemmaRuntime.buildPrompt("com.x","T","body").contains("App: com.x") );
    List<Suggestion> rules = SuggestionRules.fromNotification("com.bank", "Security", "Your verification code is 123456");
    check("rules OTP still works", rules.size()==1 && rules.get(0).actionData.equals("123456"));
    // v2.12: pill alignment geometry and multi-pill container guard
    check("align: LTR pillEdge adds visual inset", SysUiReplyHooks.Align.pillEdge(300, 500, 12, false) == 312);
    check("align: RTL pillEdge subtracts visual inset from right edge", SysUiReplyHooks.Align.pillEdge(300, 500, 12, true) == 788);
    check("align: translationX shifts pill edge flush to text column", SysUiReplyHooks.Align.translationX(306, 312, 0) == -6);
    check("align: translationX stays idempotent after shift", SysUiReplyHooks.Align.translationX(306, 306, -6) == -6);
    check("align: clampTx respects positive and negative bounds", SysUiReplyHooks.Align.clampTx(-90, 72) == -72 && SysUiReplyHooks.Align.clampTx(90, 72) == 72);
    check("align: holdsAll requires every pill in container", SysUiReplyHooks.Align.holdsAll(3, 3) && !SysUiReplyHooks.Align.holdsAll(1, 3) && !SysUiReplyHooks.Align.holdsAll(0, 0));
    // v2.12: Gemma native close guard and time-aware prompt
    GemmaRuntime.CloseGuard cg = new GemmaRuntime.CloseGuard();
    check("gemma close: idle release allowed immediately", cg.requestRelease() && !cg.isGenerating());
    check("gemma close: release deferred while generating", cg.beginGenerate() && !cg.requestRelease() && !cg.consumeDeferredRelease());
    cg.endGenerate();
    check("gemma close: deferred release consumed once after endGenerate", cg.consumeDeferredRelease() && !cg.consumeDeferredRelease());
    java.util.concurrent.atomic.AtomicBoolean closedFlag = new java.util.concurrent.atomic.AtomicBoolean(false);
    check("gemma close: closeOnce fires exactly once", GemmaRuntime.CloseGuard.closeOnce(closedFlag) && !GemmaRuntime.CloseGuard.closeOnce(closedFlag));
    check("gemma prompt: warns against impossible times", GemmaRuntime.REPLY_SYSTEM_PROMPT.contains("current time") && GemmaRuntime.REPLY_SYSTEM_PROMPT.contains("impossible"));
    // v2.12: complete device identity property overrides
    java.util.Map<String, String> verOnly = Config.buildPropertyOverrides(100000, 190000, false, "SM-S958B", "s3q", "Galaxy S27 Ultra", "s3qxxx");
    check("spoof: model off keeps only oneui and sep", verOnly.size() == 2 && "100000".equals(verOnly.get("ro.build.version.oneui")) && "190000".equals(verOnly.get("ro.build.version.sep")));
    java.util.Map<String, String> fullId = Config.buildPropertyOverrides(100000, 190000, true, "SM-S958B", "s3q", "Galaxy S27 Ultra", "s3qxxx");
    check("spoof: dlkm and boot model props set", "SM-S958B".equals(fullId.get("ro.product.system_dlkm.model")) && "SM-S958B".equals(fullId.get("ro.product.vendor_dlkm.model")) && "SM-S958B".equals(fullId.get("ro.boot.em.model")) && "SM-S958B".equals(fullId.get("ro.product.model_for_attestation")));
    check("spoof: marketing name props set", "Galaxy S27 Ultra".equals(fullId.get("ro.product.vendor.marketname")) && "Galaxy S27 Ultra".equals(fullId.get("ro.config.marketing_name")));
    check("spoof: device and product props set", "s3q".equals(fullId.get("ro.product.vendor_dlkm.device")) && "s3q".equals(fullId.get("ro.product.device_for_attestation")) && "s3qxxx".equals(fullId.get("ro.product.name")) && "s3qxxx".equals(fullId.get("ro.product.name_for_attestation")));
    java.util.Map<String, String> badCodename = Config.buildPropertyOverrides(100000, 190000, true, "SM-S958B", "BAD CODE!", "", "BAD PROD!");
    check("spoof: invalid device and product codenames ignored", !badCodename.containsKey("ro.product.device") && !badCodename.containsKey("ro.product.name") && !badCodename.containsKey("ro.config.marketing_name"));
    // v2.13: Samsung AI version floating feature spoof (20271), SoundAlive preset, and links
    check("ai: default enabled and 20271", Config.D_AI_VERSION_ON && Config.D_AI_VERSION == 20271);
    check("ai: validAiVersion range checks", Config.validAiVersion(20271) && Config.validAiVersion(20263) && !Config.validAiVersion(19999) && !Config.validAiVersion(30000));
    check("ai: floating feature getInt AI_VERSION", Integer.valueOf(20271).equals(Config.resolveFloatingFeature("getInt", Config.FF_AI_VERSION, 20271)));
    check("ai: floating feature getString AI_VERSION", "20271".equals(Config.resolveFloatingFeature("getString", Config.FF_AI_VERSION, 20271)));
    check("ai: floating feature getBoolean AI_VERSION null", Config.resolveFloatingFeature("getBoolean", Config.FF_AI_VERSION, 20271) == null);
    check("ai: floating feature getBoolean DISABLE_NATIVE_AI", Boolean.FALSE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_DISABLE_NATIVE_AI, 20271)));
    check("ai: floating feature getString DISABLE_NATIVE_AI", "FALSE".equals(Config.resolveFloatingFeature("getString", Config.FF_DISABLE_NATIVE_AI, 20271)));
    check("ai: floating feature getInt DISABLE_NATIVE_AI null", Config.resolveFloatingFeature("getInt", Config.FF_DISABLE_NATIVE_AI, 20271) == null);
    check("ai: unrelated floating feature key ignored", Config.resolveFloatingFeature("getInt", "SEC_FLOATING_FEATURE_OTHER", 20271) == null);
    check("preset: soundalive included in samsungapps", "samsungapps".equals(Config.presetFor("com.sec.android.app.soundalive")));
    check("links: official repo and huggingface urls", Config.URL_REPO.startsWith("https://github.com/") && Config.URL_GEMMA_MODEL.startsWith("https://huggingface.co/"));
    check("preset: smartcapture in default-on aiselect preset", "aiselect".equals(Config.presetFor("com.samsung.android.app.smartcapture")) && Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get("aiselect")));
    // v2.15/v2.17: Samsung Headline System UI overrides (opt-in default off since v2.17 for System UI stability)
    check("headline: default off for System UI safety", !Config.D_SYSUI_HEADLINE);
    check("headline: getBoolean persist.debug.sysui.headline true", Boolean.TRUE.equals(Config.resolveHeadlineProp("getBoolean", Config.PROP_SYSUI_HEADLINE, true)));
    check("headline: get persist.debug.sysui.headline 'true'", "true".equals(Config.resolveHeadlineProp("get", Config.PROP_SYSUI_HEADLINE, true)));
    check("headline: getInt persist.debug.sysui.headline null", Config.resolveHeadlineProp("getInt", Config.PROP_SYSUI_HEADLINE, true) == null);
    check("headline: prop null when headline toggle off", Config.resolveHeadlineProp("getBoolean", Config.PROP_SYSUI_HEADLINE, false) == null);
    check("headline: bixby effect prop forced false", Boolean.FALSE.equals(Config.resolveHeadlineProp("getBoolean", Config.PROP_BLOCK_BIXBY_EFFECT, true)) && "false".equals(Config.resolveHeadlineProp("get", Config.PROP_BLOCK_BIXBY_EFFECT, true)));
    check("headline: unrelated oneui prop never touched in SystemUI", Config.resolveHeadlineProp("getBoolean", "ro.build.version.oneui", true) == null);
    check("headline: floating AI_VERSION 20271 in SystemUI", Integer.valueOf(20271).equals(Config.resolveHeadlineFloatingFeature("getInt", Config.FF_AI_VERSION, true, 20271)));
    check("headline: floating AI_VERSION enforces 20271 floor", "20271".equals(Config.resolveHeadlineFloatingFeature("getString", Config.FF_AI_VERSION, true, 20263)));
    check("headline: floating AI_VERSION null when headline toggle off", Config.resolveHeadlineFloatingFeature("getInt", Config.FF_AI_VERSION, false, 20271) == null);
    check("headline: floating DISABLE_NATIVE_AI untouched in SystemUI", Config.resolveHeadlineFloatingFeature("getBoolean", Config.FF_DISABLE_NATIVE_AI, true, 20271) == null);
    check("headline: unrelated floating feature untouched in SystemUI", Config.resolveHeadlineFloatingFeature("getInt", "SEC_FLOATING_FEATURE_OTHER", true, 20271) == null);
    // v2.16: manual GitHub Releases OTA update checker
    check("ota: compareVersions 2.16 > 2.15", UpdateChecker.compareVersions("2.16", "2.15") > 0);
    check("ota: compareVersions numeric 2.15 > 2.9", UpdateChecker.compareVersions("2.15", "2.9") > 0);
    check("ota: compareVersions 2.15.1 > 2.15", UpdateChecker.compareVersions("2.15.1", "2.15") > 0);
    check("ota: compareVersions 3.0 > 2.99", UpdateChecker.compareVersions("3.0", "2.99") > 0);
    check("ota: compareVersions v2.16 == 2.16", UpdateChecker.compareVersions("v2.16", "2.16") == 0);
    check("ota: compareVersions strips suffix 2.16-rc1 == 2.16", UpdateChecker.compareVersions("v2.16-rc1", "2.16") == 0);
    check("ota: compareVersions invalid safe", UpdateChecker.compareVersions("", "2.16") == 0 && UpdateChecker.compareVersions(null, "2.16") == 0 && UpdateChecker.compareVersions("abc", "2.16") == 0);
    UpdateChecker.ReleaseInfo nextApk = new UpdateChecker.ReleaseInfo("v4.5.0","",Config.URL_LATEST_RELEASE,"app.apk",null,"");
    check("alerts: new stable release",UpdateChecker.shouldNotify("4.4.1",nextApk,""));
    check("alerts: no repeated alert",!UpdateChecker.shouldNotify("4.4.1",nextApk,"4.5.0"));
    check("alerts: ignore installed or older",!UpdateChecker.shouldNotify("4.5.0",nextApk,"") && !UpdateChecker.shouldNotify("5.0",nextApk,""));
    check("alerts: skip missing asset and beta",!UpdateChecker.shouldNotify("4.4.1",new UpdateChecker.ReleaseInfo("v4.5.0","","",null,null,""),"") &&
        !UpdateChecker.shouldNotify("4.4.1",new UpdateChecker.ReleaseInfo("v4.5.0-beta","","","app.apk",null,""),""));
    check("ota: isNewer true/false cases", UpdateChecker.isNewer("2.15", "v2.16") && !UpdateChecker.isNewer("2.16", "v2.16") && !UpdateChecker.isNewer("2.16", "v2.15"));
    String sampleRelJson = "{\"tag_name\":\"v2.16\",\"name\":\"One UI 10 Spoofer v2.16\",\"draft\":false,\"prerelease\":false,"
        + "\"html_url\":\"https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/tag/v2.16\","
        + "\"body\":\"Added manual OTA update checker.\","
        + "\"assets\":["
        + "{\"name\":\"oneuimodule2-v2.16.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/download/v2.16/oneuimodule2-v2.16.apk\"},"
        + "{\"name\":\"One-UI-version-check-v2.0.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/download/v2.16/One-UI-version-check-v2.0.apk\"}"
        + "]}";
    UpdateChecker.ReleaseInfo parsedRel = UpdateChecker.parseReleaseJson(sampleRelJson);
    check("ota: parseReleaseJson extracts tag and htmlUrl", parsedRel != null && "v2.16".equals(parsedRel.tagName) && parsedRel.htmlUrl.endsWith("/tag/v2.16"));
    check("ota: parseReleaseJson extracts main and test APK urls", parsedRel != null && parsedRel.apkDownloadUrl != null && parsedRel.apkDownloadUrl.endsWith("oneuimodule2-v2.16.apk") && parsedRel.testApkDownloadUrl != null && parsedRel.testApkDownloadUrl.endsWith("One-UI-version-check-v2.0.apk"));
    check("ota: parseReleaseJson rejects draft release", UpdateChecker.parseReleaseJson("{\"tag_name\":\"v2.17\",\"draft\":true,\"prerelease\":false}") == null);
    check("ota: parseReleaseJson rejects prerelease", UpdateChecker.parseReleaseJson("{\"tag_name\":\"v2.17-beta1\",\"draft\":false,\"prerelease\":true}") == null);
    UpdateChecker.ReleaseInfo untrustedAsset = UpdateChecker.parseReleaseJson("{\"tag_name\":\"v2.17\",\"draft\":false,\"prerelease\":false,\"html_url\":\"https://evil.example/r\",\"assets\":[{\"name\":\"oneuimodule2-v2.17.apk\",\"browser_download_url\":\"https://evil.example/a.apk\"}]}");
    check("ota: parseReleaseJson rejects untrusted asset and html urls", untrustedAsset != null && untrustedAsset.apkDownloadUrl == null && Config.URL_LATEST_RELEASE.equals(untrustedAsset.htmlUrl));
    check("ota: parseReleaseJson rejects invalid json", UpdateChecker.parseReleaseJson("not json") == null && UpdateChecker.parseReleaseJson("") == null);
    String previewAsset = "Features-Unlocker-4.7.3-Preview.apk";
    String previewItem = "{\"tag_name\":\"v4.7.3-preview\",\"draft\":false,\"prerelease\":true,"
        + "\"html_url\":\"" + Config.ALLOWED_RELEASE_PREFIX + "tag/v4.7.3-preview\","
        + "\"assets\":[{\"name\":\"" + previewAsset + "\",\"browser_download_url\":\""
        + Config.ALLOWED_RELEASE_PREFIX + "download/v4.7.3-preview/" + previewAsset + "\"}]}";
    UpdateChecker.ReleaseInfo previewResult = UpdateChecker.parsePreviewFeed("[" + sampleRelJson + ","
        + previewItem.replace("4.7.3","4.7.10") + "," + previewItem + "]");
    check("ota: newest numeric preview in mixed list", previewResult != null
        && previewResult.tagName.equals("v4.7.10-preview")
        && previewResult.apkDownloadUrl.endsWith("Features-Unlocker-4.7.10-Preview.apk"));
    check("ota: Full and Preview never cross channels", UpdateChecker.parseReleaseJson(previewItem) == null
        && UpdateChecker.parsePreviewFeed("[" + sampleRelJson + "]") == null
        && !UpdateChecker.shouldNotify("4.7.2", previewResult, "", false)
        && !UpdateChecker.shouldNotify("4.4.1-preview", nextApk, "", true));
    check("ota: Preview alert only once for later versions",
        UpdateChecker.shouldNotify("4.7.3-preview", previewResult, "", true)
        && !UpdateChecker.shouldNotify("4.7.3-preview", previewResult, "v4.7.10-preview", true)
        && !UpdateChecker.shouldNotify("4.7.10-preview", previewResult, "", true));
    check("ota: Preview rejects drafts, wrong package, wrong asset path and untrusted hosts",
        UpdateChecker.parsePreviewFeed("[" + previewItem.replace("\"draft\":false","\"draft\":true") + "]") == null
        && UpdateChecker.parsePreviewFeed("[" + previewItem.replace(previewAsset,"oneuimodule2-v4.7.3.apk") + "]") == null
        && UpdateChecker.parsePreviewFeed("[" + previewItem.replace("download/v4.7.3","download/v4.7.1") + "]") == null
        && UpdateChecker.parsePreviewFeed("[" + previewItem.replace("github.com","example.com") + "]") == null
        && UpdateChecker.parsePreviewFeed("invalid") == null);
    check("ota: config latest release urls pinned to repo", Config.URL_LATEST_RELEASE_API.startsWith("https://api.github.com/repos/FranklyCreative/") && Config.URL_LATEST_RELEASE.startsWith(Config.ALLOWED_RELEASE_PREFIX));
    UpdateChecker.ReleaseInfo fuRel = UpdateChecker.parseReleaseJson("{\"tag_name\":\"v2.17\",\"draft\":false,\"prerelease\":false,\"assets\":[{\"name\":\"FeaturesUnlocker-v2.17.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/download/v2.17/FeaturesUnlocker-v2.17.apk\"}]}");
    check("ota: parseReleaseJson also accepts FeaturesUnlocker APK name", fuRel != null && fuRel.apkDownloadUrl != null && fuRel.apkDownloadUrl.endsWith("FeaturesUnlocker-v2.17.apk"));
    // v2.16: built-in :spoofcheck process detection
    check("selftest: matches :spoofcheck only for module pkg", Config.isSelfTestProcess(Config.PKG, Config.PKG + ":spoofcheck") && !Config.isSelfTestProcess(Config.PKG, Config.PKG) && !Config.isSelfTestProcess("com.other", "com.other:spoofcheck"));
    // v2.16: RestartHelper safety and minimal restart planning
    check("restart: allows safe target pkg and blocks system/self/injection", RestartHelper.isSafePackageToStop("com.samsung.android.app.smartcapture") && !RestartHelper.isSafePackageToStop("com.android.systemui") && !RestartHelper.isSafePackageToStop("com.android.settings") && !RestartHelper.isSafePackageToStop(Config.PKG) && !RestartHelper.isSafePackageToStop("com.foo;rm -rf /"));
    java.util.Map<String, Boolean> pBase = new java.util.LinkedHashMap<>();
    pBase.put("aiselect", true); pBase.put("camera", false); pBase.put("samsung_camera", false); pBase.put("test", false); pBase.put("goodlock", false); pBase.put("samsungapps", false); pBase.put("store", false); pBase.put("settings", false);
    RestartHelper.PrefsSnapshot snapBase = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase);
    check("restart: no changes means no actions", !RestartHelper.computePlan(snapBase, snapBase).hasActions());
    check("sensitive hosts stay blocked even in any-scoped mode",
        Config.isBlocked("com.android.settings", null) && Config.isBlocked("com.samsung.android.settings", null)
        && Config.isBlocked("com.sec.android.app.samsungapps", null));
    check("payment apps on the exclusion list stay out of hooks and restart plans",
        Config.isBlocked("com.samsung.android.spay", null)
        && Config.isBlocked("com.samsung.android.wallet", null)
        && Config.isBlocked("com.samsung.android.samsungpass", null)
        && !RestartHelper.isSafePackageToStop("com.samsung.android.spay")
        && !RestartHelper.isSafePackageToStop("com.samsung.android.wallet")
        && !RestartHelper.isSafePackageToStop("com.samsung.android.samsungpass"));
    check("other scoped apps are opt-in",
        !Config.D_ANY_SCOPED && Config.presetFor("org.example.unlisted") == null);
    for (Config.AppGate gate : Config.AppGate.values()) {
      java.util.Map<String, Boolean> switches = new java.util.LinkedHashMap<>(pBase);
      check(gate.key + " defaults off", !gate.applies(gate.pkg, true, true, switches));
      switches.put(gate.key, true);
      check(gate.key + " targets only the opted-in suite and preset", gate.applies(gate.pkg, true, true, switches)
          && !gate.applies(gate.pkg, false, true, switches)
          && !gate.applies(gate.pkg, true, false, switches)
          && !gate.applies("com.android.settings", true, true, switches)
          && !gate.applies("com.samsung.android.app.memory", true, true, switches)
          && !gate.applies(gate.pkg, true, true, java.util.Collections.singletonMap(gate.key, "true")));
      RestartHelper.PrefsSnapshot changedGate = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true,
          20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, switches);
      check(gate.key + " only restarts its app in both directions",
          RestartHelper.computePlan(snapBase, changedGate).packagesToForceStop.equals(java.util.Collections.singletonList(gate.pkg))
          && RestartHelper.computePlan(changedGate, snapBase).packagesToForceStop.equals(java.util.Collections.singletonList(gate.pkg)));
      check(gate.key + " backup roundtrip", Boolean.TRUE.equals(SettingsBackupHelper.parseJson(
          SettingsBackupHelper.exportJson(java.util.Collections.singletonMap(gate.key, true))).get(gate.key)));
    }
    check("Gemma note length bounds", NoteTask.valid(NoteTask.SAMPLE, true)
        && !NoteTask.valid("short", false) && !NoteTask.valid("a".repeat(79), true)
        && NoteTask.valid("a".repeat(80), true) && !NoteTask.valid("a".repeat(901), false));
    check("Gemma accepts labelled JSON", "Calm".equals(NoteTask.parse("{\"mood\":\"Calm\"}", true))
        && "Sam walked.".equals(NoteTask.parse("{\"summary\":\"Sam walked.\"}", false)));
    check("Gemma accepts fenced JSON with or without a json label",
        "Calm".equals(NoteTask.parse("```json\n{\"mood\":\"Calm\"}\n```", true))
        && "Calm".equals(NoteTask.parse("```JSON\n{\"mood\":\"Calm\"}\n```", true))
        && "Sam walked.".equals(NoteTask.parse("```\n{\"summary\":\"Sam walked.\"}\n```", false)));
    check("Gemma rejects unsupported labels and invalid structure",
        NoteTask.parse("{\"mood\":\"Unknown\"}", true) == null
        && NoteTask.parse("{\"mood\":\"Sad\",\"mood\":\"Happy\"}", true) == null
        && NoteTask.parse("{\"mood\":\"Happy\"} more", true) == null
        && NoteTask.parse("{\"summary\":true}", false) == null
        && NoteTask.parse("{\"summary\":\"hello\\nworld\"}", false) == null
        && NoteTask.parse("{\"summary\":\"aaaaaaaaaa\"}", true) == null
        && NoteTask.parse("a".repeat(1001), false) == null);
    RestartHelper.PrefsSnapshot snapHeadlineOff = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase);
    RestartHelper.RestartPlan planHl = RestartHelper.computePlan(snapBase, snapHeadlineOff);
    check("restart: headline toggle restarts System UI only", planHl.needsSystemUiRestart && planHl.packagesToForceStop.isEmpty());
    RestartHelper.PrefsSnapshot snapAiChanged = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20272, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase);
    RestartHelper.RestartPlan planAi = RestartHelper.computePlan(snapBase, snapAiChanged);
    check("restart: AI change with headline ON restarts System UI and smartcapture", planAi.needsSystemUiRestart && planAi.packagesToForceStop.contains("com.samsung.android.app.smartcapture"));
    RestartHelper.PrefsSnapshot snapAiNoHl = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20272, false, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase);
    RestartHelper.RestartPlan planAiNoHl = RestartHelper.computePlan(snapHeadlineOff, snapAiNoHl);
    check("restart: AI change with headline OFF skips System UI restart", !planAiNoHl.needsSystemUiRestart && planAiNoHl.packagesToForceStop.contains("com.samsung.android.app.smartcapture"));
    java.util.Map<String, Boolean> pOff = new java.util.LinkedHashMap<>(pBase);
    pOff.put("aiselect", false);
    RestartHelper.PrefsSnapshot snapPresetOff = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pOff);
    check("restart: turning preset OFF stops its package to clear old spoof", RestartHelper.computePlan(snapBase, snapPresetOff).packagesToForceStop.contains("com.samsung.android.app.smartcapture"));
    // v2.16: BugReportCollector privacy sanitization and GitHub issue URL builder
    String rawLog = "User sam@example.com at 198.51.100.42 id 123456789012 loaded com.samsung.android.app.smartcapture v2.16";
    String cleanLog = BugReportCollector.sanitizeLogLine(rawLog);
    check("bugreport: sanitizeLogLine redacts email, IP, and long numbers", !cleanLog.contains("sam@example.com") && !cleanLog.contains("198.51.100.42") && !cleanLog.contains("123456789012") && cleanLog.contains("com.samsung.android.app.smartcapture"));
    check("bugreport: unavailable AI sentinel is not displayed as a version",
        "unavailable or unset".equals(BugReportCollector.formatAiVersion(-1))
        && "20263".equals(BugReportCollector.formatAiVersion(20263)));
    String issueUrl = BugReportCollector.buildGitHubIssueUrl("Report SM-S948B", "Line 1\nLine 2");
    check("bugreport: buildGitHubIssueUrl encodes query params", issueUrl.startsWith(Config.URL_NEW_ISSUE + "?title=") && issueUrl.contains("&body="));
    // v2.16: Samsung Camera crash safety (experimental opt-in preset + skip model spoof in Camera)
    check("camera: samsung_camera preset is separate and OFF by default", "samsung_camera".equals(Config.presetFor("com.sec.android.app.camera")) && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("samsung_camera")));
    check("camera: clock and weather stay ON by default", "camera".equals(Config.presetFor("com.sec.android.app.clockpackage")) && "camera".equals(Config.presetFor("com.sec.android.daemonapp")) && Boolean.TRUE.equals(Config.PRESET_DEFAULTS.get("camera")));
    check("camera: shouldSkipModelSpoof protects Samsung Camera", Config.shouldSkipModelSpoof("com.sec.android.app.camera") && !Config.shouldSkipModelSpoof("uk.localresearch.oneuicheck"));
    // v2.17: Optional Galaxy AI Object Eraser floating feature flags & Photo Editor preset
    check("eraser: photoeditor preset OFF by default", "photoeditor".equals(Config.presetFor("com.sec.android.mimage.photoretouching")) && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("photoeditor")));
    check("eraser: enabled in Gallery & PhotoEditor only", Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OBJECT_ERASER, 20271, true, true, "com.sec.android.gallery3d")) && "TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_SHADOW_ERASER, 20271, true, true, "com.sec.android.mimage.photoretouching")) && Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OBJECT_ERASER, 20271, true, true, "com.samsung.android.app.smartcapture") == null);
    check("eraser: disabled returns null even in Gallery", Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OBJECT_ERASER, 20271, true, false, "com.sec.android.gallery3d") == null);
    RestartHelper.PrefsSnapshot snapEraserOn = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase, true);
    RestartHelper.RestartPlan planEraser = RestartHelper.computePlan(snapBase, snapEraserOn);
    check("eraser: toggling Object Eraser stops Gallery and Photo Editor", planEraser.packagesToForceStop.contains("com.sec.android.gallery3d") && planEraser.packagesToForceStop.contains("com.sec.android.mimage.photoretouching"));
    // v2.17: CompatChecker version compare & device profiles
    check("compat: dotted version comparison", CompatChecker.compareDottedVersion("6.3.50", "6.3.50") == 0 && CompatChecker.compareDottedVersion("6.3.50", "6.3.49") > 0 && CompatChecker.compareDottedVersion("6.3.49", "6.3.50") < 0 && CompatChecker.compareDottedVersion("5.0.10.86-beta", "5.0.9.99") > 0 && CompatChecker.compareDottedVersion(null, "6.3.50") < 0);
    CompatChecker.DeviceSnapshot s26u = new CompatChecker.DeviceSnapshot(37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0.00.52", true, "4.0.11.26", true, true, true, true, true);
    java.util.Map<String, CompatChecker.FeatureStatus> evS26 = CompatChecker.evaluate(s26u);
    check("compat: S26U One UI 9.5 Beta has AI Select, Headline, Object Eraser, Torch available", evS26.get(CompatChecker.CAT_AI_SELECT).available && evS26.get(CompatChecker.CAT_HEADLINE).available && evS26.get(CompatChecker.CAT_OBJECT_ERASER).available && evS26.get(CompatChecker.CAT_TORCH_FIX).available);
    CompatChecker.DeviceSnapshot oui9Stock = new CompatChecker.DeviceSnapshot(36, 90000, 20261, "6.1.20", "4.9.0", null, false, "3.9.10", true, false, false, true, true);
    java.util.Map<String, CompatChecker.FeatureStatus> ev9 = CompatChecker.evaluate(oui9Stock);
    check("compat: One UI 9.0 stock marks Headline and AI Select unavailable", !ev9.get(CompatChecker.CAT_HEADLINE).available && !ev9.get(CompatChecker.CAT_AI_SELECT).available && ev9.get(CompatChecker.CAT_AI_CORE).available);
    CompatChecker.DeviceSnapshot oui9Updated = new CompatChecker.DeviceSnapshot(36, 90000, 20261, "6.3.50", "5.0.10.86", null, false, "3.9.10", true, false, false, true, true);
    check("compat: One UI 9.0 with Capture 6.3.50 + Bixby 5.0.10.86 enables AI Select", CompatChecker.evaluate(oui9Updated).get(CompatChecker.CAT_AI_SELECT).available && !CompatChecker.evaluate(oui9Updated).get(CompatChecker.CAT_HEADLINE).available);
    CompatChecker.DeviceSnapshot oui61 = new CompatChecker.DeviceSnapshot(34, 60101, 20241, "5.9.0", "5.0.10.86", null, false, null, true, false, false, true, true);
    check("compat: One UI 6.1 Android 14 marks AI Select and Photo Editor unavailable", !CompatChecker.evaluate(oui61).get(CompatChecker.CAT_AI_SELECT).available && !CompatChecker.evaluate(oui61).get(CompatChecker.CAT_OBJECT_ERASER).available && CompatChecker.evaluate(oui61).get(CompatChecker.CAT_AI_CORE).available);
    // v2.17: TorchFixHelper pure-Java XML, mount, and ZIP builder checks
    check("torch: hasFlashlightFlag true and false", TorchFixHelper.hasFlashlightFlag("<resources>\n    <local name=\"SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT\" value=\"true\"/>\n</resources>") && !TorchFixHelper.hasFlashlightFlag("<resources><local name=\"OTHER\" value=\"true\"/></resources>"));
    String patchedXml = TorchFixHelper.patchCameraFeatureXml("<resources>\n    <local name=\"FOO\" value=\"1\"/>\n</resources>\n");
    check("torch: patchCameraFeatureXml inserts flag before </resources>", patchedXml != null && TorchFixHelper.hasFlashlightFlag(patchedXml) && patchedXml.contains("</resources>"));
    check("torch: isCameraFeatureBindMounted detects mount", TorchFixHelper.isCameraFeatureBindMounted("/dev/block/dm-0 /system/cameradata/camera-feature.xml ext4 ro 0 0\n") && !TorchFixHelper.isCameraFeatureBindMounted("/dev/block/dm-0 /system ext4 ro 0 0\n"));
    boolean zipOk = false;
    try {
      byte[] zb = TorchFixHelper.buildModuleZipBytes("id=camera_feature_flashlight\n".getBytes("UTF-8"), "#!/system/bin/sh\n".getBytes("UTF-8"), "#!/system/bin/sh\nFLAG='SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT'\n".getBytes("UTF-8"));
      java.util.Set<String> names = new java.util.HashSet<>();
      try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zb))) {
        java.util.zip.ZipEntry ze;
        while ((ze = zis.getNextEntry()) != null) names.add(ze.getName());
      }
      zipOk = names.contains("module.prop") && names.contains("customize.sh") && names.contains("post-fs-data.sh") && names.size() == 3;
    } catch (Throwable ignored) {}
    check("torch: buildModuleZipBytes emits exact 3 KernelSU/Magisk entries", zipOk);
    // v2.17: SysUiCrashGuard circuit breaker prevents System UI crash loops
    java.util.List<Long> cg1 = SysUiCrashGuard.pruneAndAppend(java.util.Arrays.asList(1000L, 5000L), 40000L, 30000L, 8);
    check("crashguard: prunes timestamps outside 30s window", cg1.size() == 1 && cg1.get(0) == 40000L && !SysUiCrashGuard.isCrashLoop(cg1, 40000L, 30000L, 3));
    java.util.List<Long> cg2 = SysUiCrashGuard.pruneAndAppend(java.util.Arrays.asList(10000L, 18000L), 25000L, 30000L, 8);
    check("crashguard: triggers safe mode on 3 starts within 30s", cg2.size() == 3 && SysUiCrashGuard.isCrashLoop(cg2, 25000L, 30000L, 3));
    java.util.List<Long> cgParsed = SysUiCrashGuard.parse(SysUiCrashGuard.serialize(cg2) + "badline\n");
    check("crashguard: serialize and parse roundtrip ignores junk", cgParsed.equals(cg2));
    check("crashguard: fresh key sysui_headline_v2 prevents upgrade crash loops", "sysui_headline_v2".equals(Config.K_SYSUI_HEADLINE));
    // v2.19: Writing Assist, Transcript Assist, Photo Assist, Bixby A-series AI-safe mode, and Galaxy AI edge glow
    check("early-oneui: shouldSkipVersionSpoof protects AI Assist, Photo Assist, and Bixby",
        Config.shouldSkipVersionSpoof("com.samsung.android.honeyboard")
        && Config.shouldSkipVersionSpoof("com.sec.android.app.voicenote")
        && Config.shouldSkipVersionSpoof("com.samsung.android.intellivoiceservice")
        && Config.shouldSkipVersionSpoof("com.samsung.android.visual.cloudcore")
        && Config.shouldSkipVersionSpoof("com.samsung.android.aicore")
        && Config.shouldSkipVersionSpoof("com.sec.android.mimage.photoretouching")
        && Config.shouldSkipVersionSpoof("com.samsung.android.bixby.agent")
        && !Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture")
        && !Config.shouldSkipVersionSpoof("uk.localresearch.oneuicheck"));
    check("ai-assist: writing_assist, transcript_assist, and bixby presets exist and OFF by default",
        "writing_assist".equals(Config.presetFor("com.samsung.android.honeyboard"))
        && "writing_assist".equals(Config.presetFor("com.samsung.android.intellivoiceservice"))
        && "transcript_assist".equals(Config.presetFor("com.sec.android.app.voicenote"))
        && "bixby".equals(Config.presetFor("com.samsung.android.bixby.agent"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("writing_assist"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("transcript_assist"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("bixby")));
    check("ai-assist: photoeditor preset includes visual.cloudcore and aicore",
        "photoeditor".equals(Config.presetFor("com.sec.android.mimage.photoretouching"))
        && "photoeditor".equals(Config.presetFor("com.samsung.android.visual.cloudcore"))
        && "photoeditor".equals(Config.presetFor("com.samsung.android.aicore")));
    check("ai-assist: Writing Assist flags resolved safely (honeyboard cloud-safe, intellivoiceservice/scs full)",
        "0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, true, "com.samsung.android.honeyboard"))
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, "com.samsung.android.honeyboard") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, "com.samsung.android.honeyboard") == null
        && "3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, "com.samsung.android.intellivoiceservice"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, "com.samsung.android.intellivoiceservice"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, "com.samsung.android.scs"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, true, "com.samsung.android.honeyboard"))
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, true, "com.samsung.android.app.smartcapture") == null);
    check("ai-assist: Transcript Assist clears AWESOME_INTELLIGENCE in voicenote and intellivoiceservice",
        "".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, true, "com.sec.android.app.voicenote"))
        && Boolean.FALSE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, true, "com.samsung.android.intellivoiceservice")));
    check("ai-assist: Bixby sep_basic and long key flags resolved in bixby.agent only",
        "sep_basic".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, true, false, true, "com.samsung.android.bixby.agent"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_BIXBY_LONG_KEY, 20271, true, false, true, "com.samsung.android.bixby.agent"))
        && Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, true, false, true, "com.samsung.android.honeyboard") == null);
    check("ai-assist: Photo Assist flags resolved in visual.cloudcore & gallery3d",
        Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_MIDAS_PRO, 20271, true, true, false, "com.samsung.android.visual.cloudcore"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_STYLE_TRANSFER, 20271, true, true, false, "com.samsung.android.visual.cloudcore"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_C2PA, 20271, true, true, false, "com.sec.android.gallery3d"))
        && "TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_GALLERY_PBE, 20271, true, true, false, "com.sec.android.gallery3d"))
        && "GENIMAGE".equals(Config.resolveFloatingFeature("getString", Config.FF_GALLERY_BEST_FACE, 20271, true, true, false, "com.sec.android.gallery3d")));
    check("early-oneui: legacy One UI 6.1 FRAMEWORK_CONFIG_AI_VERSION and SUPPORT_GENAI resolved",
        Integer.valueOf(20271).equals(Config.resolveFloatingFeature("getInt", Config.FF_FRAMEWORK_AI_VERSION, 20271, true, false, false, "com.samsung.android.honeyboard"))
        && "20271".equals(Config.resolveFloatingFeature("getString", Config.FF_FRAMEWORK_AI_VERSION, 20271, true, false, false, "com.samsung.android.honeyboard"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_GENAI, 20271, true, false, false, "com.samsung.android.honeyboard")));
    RestartHelper.PrefsSnapshot snapAssistOn = new RestartHelper.PrefsSnapshot(true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase, false, true);
    RestartHelper.RestartPlan planAssist = RestartHelper.computePlan(snapBase, snapAssistOn);
    check("ai-assist: toggling aiAssistSuite stops keyboard, voicenote, intellivoice, bixby; eraser stops cloudcore & aicore",
        planAssist.packagesToForceStop.contains("com.samsung.android.honeyboard")
        && planAssist.packagesToForceStop.contains("com.sec.android.app.voicenote")
        && planAssist.packagesToForceStop.contains("com.samsung.android.intellivoiceservice")
        && planAssist.packagesToForceStop.contains("com.samsung.android.bixby.agent")
        && planEraser.packagesToForceStop.contains("com.samsung.android.visual.cloudcore")
        && planEraser.packagesToForceStop.contains("com.samsung.android.aicore"));
    CompatChecker.DeviceSnapshot oui31 = new CompatChecker.DeviceSnapshot(30, 30100, -1, null, null, null, false, null, true, false, false, true, true, "5.2.0", "21.3.0", null, null, null);
    java.util.Map<String, CompatChecker.FeatureStatus> ev31 = CompatChecker.evaluate(oui31);
    check("compat: Writing & Transcript Assist evaluated cleanly on One UI 3.1 SDK 30",
        ev31.get(CompatChecker.CAT_WRITING_TRANSCRIPT).available && ev31.get(CompatChecker.CAT_AI_CORE).available && !ev31.get(CompatChecker.CAT_HEADLINE).available);
    check("glow: AiEdgeGlowOverlay envelope and durations valid",
        AiEdgeGlowOverlay.envelope(0f) == 0f
        && AiEdgeGlowOverlay.envelope(-0.5f) == 0f
        && AiEdgeGlowOverlay.envelope(0.20f) > 0.9f
        && AiEdgeGlowOverlay.envelope(1f) == 0f
        && AiEdgeGlowOverlay.envelope(1.5f) == 0f
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.OPEN) > 0L
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.SAVE) > 0L
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.APPLY) > 0L);
    java.util.Set<String> diagSet = new java.util.HashSet<>(java.util.Arrays.asList(Config.DIAGNOSTIC_PACKAGES));
    check("diag: DIAGNOSTIC_PACKAGES includes AI Assist, Photo Assist, and Bixby packages",
        diagSet.contains("com.samsung.android.honeyboard")
        && diagSet.contains("com.sec.android.app.voicenote")
        && diagSet.contains("com.samsung.android.intellivoiceservice")
        && diagSet.contains("com.samsung.android.visual.cloudcore")
        && diagSet.contains("com.samsung.android.aicore")
        && diagSet.contains("com.samsung.android.bixby.agent"));

    // ==================== v3.0 COMPREHENSIVE CHECKS ====================
    // 1. Config v3.0 keys, defaults, URLs, matchers & presets
    check("v3.0 config: new keys and safe defaults",
        "health_assist".equals(Config.K_HEALTH_ASSIST) && !Config.D_HEALTH_ASSIST
        && "now_suite".equals(Config.K_NOW_SUITE) && !Config.D_NOW_SUITE
        && "edge_glow".equals(Config.K_EDGE_GLOW) && Config.D_EDGE_GLOW
        && "setup_guide_dismissed".equals(Config.K_SETUP_GUIDE_DISMISSED) && !Config.D_SETUP_GUIDE_DISMISSED
        && "ff_sep_basic_boost".equals(Config.K_FF_SEP_BASIC_BOOST) && !Config.D_FF_SEP_BASIC_BOOST
        && "manual_override_".equals(Config.K_OVERRIDE_PREFIX)
        && "sysui_inline_replies".equals(Config.K_SYSUI_INLINE_REPLIES) && !Config.D_SYSUI_INLINE_REPLIES);
    check("v3.0 config: official setup & creator URLs verified",
        "https://github.com/tiann/KernelSU/releases".equals(Config.URL_KERNELSU)
        && "https://github.com/topjohnwu/Magisk/releases".equals(Config.URL_MAGISK)
        && "https://github.com/Dr-TSNG/ZygiskNext/releases".equals(Config.URL_ZYGISKNEXT)
        && "https://github.com/JingMatrix/Vector/releases".equals(Config.URL_VECTOR)
        && "https://github.com/JingMatrix/LSPosed/releases".equals(Config.URL_LSPOSED)
        && "https://buymeacoffee.com/frankonedigital".equals(CoffeePrompt.URL)
        && "https://x.com/frankonedigital".equals(Config.URL_X_PROFILE)
        && "https://frankonedigital.com".equals(Config.URL_WEBSITE));
    check("v3.0 config: expanded presets exist, OFF by default, and Camera never leaks into AI presets",
        "writing_assist".equals(Config.presetFor("com.samsung.android.scs"))
        && "bixby".equals(Config.presetFor("com.samsung.android.bixby.wakeup"))
        && "photoeditor".equals(Config.presetFor("com.samsung.android.photoremasterservice"))
        && "photoeditor".equals(Config.presetFor("com.samsung.android.app.sketchbook"))
        && "health_assist".equals(Config.presetFor("com.sec.android.app.shealth"))
        && "now_suite".equals(Config.presetFor("com.samsung.android.smartsuggestions"))
        && "now_suite".equals(Config.presetFor("com.samsung.android.app.dressroom"))
        && "galaxy_ai_more".equals(Config.presetFor("com.sec.android.app.sbrowser"))
        && "galaxy_ai_more".equals(Config.presetFor("com.samsung.android.audioaiservice"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("health_assist"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("now_suite"))
        && Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("galaxy_ai_more"))
        && "samsung_camera".equals(Config.presetFor("com.sec.android.app.camera")));
    check("v3.0 config: target matchers match exact v3.0 package families",
        Config.isBixbyOrCaptureTarget("com.samsung.android.app.smartcapture")
        && Config.isBixbyOrCaptureTarget("com.samsung.android.bixby.wakeup")
        && !Config.isBixbyOrCaptureTarget("com.sec.android.gallery3d")
        && Config.isAiAssistTarget("com.samsung.android.scs")
        && Config.isAiAssistTarget("com.samsung.android.bixby.wakeup")
        && Config.isObjectEraserTarget("com.samsung.android.app.sketchbook")
        && Config.isObjectEraserTarget("com.samsung.android.photoremasterservice")
        && Config.isHealthAssistTarget("com.sec.android.app.shealth")
        && !Config.isHealthAssistTarget("com.sec.android.gallery3d")
        && Config.isNowSuiteTarget("com.samsung.android.smartsuggestions")
        && Config.isNowSuiteTarget("com.samsung.android.app.dressroom")
        && Config.isMoreAiTarget("com.samsung.android.app.interpreter")
        && Config.isMoreAiTarget("com.sec.android.app.vepreload")
        && Config.isMoreAiTarget("com.samsung.android.video"));
    check("v3.0 config: shouldSkipVersionSpoof SDK-aware protects SmartCapture on SDK < 37",
        Config.shouldSkipVersionSpoof("com.samsung.android.scs")
        && Config.shouldSkipVersionSpoof("com.sec.android.app.shealth")
        && Config.shouldSkipVersionSpoof("com.samsung.android.smartsuggestions")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.dressroom")
        && Config.shouldSkipVersionSpoof("com.sec.android.app.sbrowser")
        && !Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture", 35)
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture", 36)
        && !Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture", 37)
        && !Config.shouldSkipVersionSpoof("com.samsung.android.app.smartcapture", 0));
    check("v3.0 config: DIAGNOSTIC_PACKAGES includes all new v3.0 Samsung AI packages",
        diagSet.contains("com.sec.android.app.shealth")
        && diagSet.contains("com.samsung.android.scs")
        && diagSet.contains("com.samsung.android.bixby.wakeup")
        && diagSet.contains("com.samsung.android.app.sketchbook")
        && diagSet.contains("com.samsung.android.photoremasterservice")
        && diagSet.contains("com.samsung.android.app.dressroom")
        && diagSet.contains("com.sec.android.app.sbrowser")
        && diagSet.contains("com.samsung.android.app.telephonyui")
        && diagSet.contains("com.samsung.android.app.interpreter")
        && diagSet.contains("com.sec.android.app.vepreload")
        && diagSet.contains("com.samsung.android.video")
        && diagSet.contains("com.samsung.android.audioaiservice")
        && diagSet.contains("com.samsung.android.smartsuggestions"));

    // 2. Config 9-arg resolveFloatingFeature & 5-arg resolveHeadlineFloatingFeature
    check("v3.0 ff: Ask Bixby COMMON_SUPPORT_BIXBY enabled on SmartCapture and Bixby only",
        Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_BIXBY, 20271, true, false, false, false, false, "com.samsung.android.app.smartcapture"))
        && "TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SUPPORT_BIXBY, 20271, true, false, false, false, false, "com.samsung.android.bixby.wakeup"))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_BIXBY, 20271, true, false, false, false, false, "com.sec.android.gallery3d") == null);
    check("v3.0 ff: Honeyboard cloud-safe Writing Assist omits OFFLINE_LLM & FOUNDATION_MODEL",
        "0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, true, false, false, "com.samsung.android.honeyboard"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, true, false, false, "com.samsung.android.honeyboard"))
        && "".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, true, false, false, "com.samsung.android.honeyboard"))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, false, false, "com.samsung.android.honeyboard") == null
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, false, false, "com.samsung.android.honeyboard") == null
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, false, false, "com.sec.android.app.voicenote"))
        && "3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, false, false, "com.samsung.android.scs")));
    check("v3.0 ff: Bixby Agent & Wakeup resolve barge-in, PDC, long-key, sep_basic",
        Integer.valueOf(2).equals(Config.resolveFloatingFeature("getInt", Config.FF_BIXBY_BARGEIN_FUNC, 20271, true, false, true, false, false, "com.samsung.android.bixby.agent"))
        && "2".equals(Config.resolveFloatingFeature("getString", Config.FF_BIXBY_BARGEIN_FUNC, 20271, true, false, true, false, false, "com.samsung.android.bixby.wakeup"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_PDC, 20271, true, false, true, false, false, "com.samsung.android.bixby.wakeup"))
        && "sep_basic".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, true, false, true, false, false, "com.samsung.android.bixby.wakeup")));
    check("v3.0 ff: Health Assist resolves flags in shealth only when enabled",
        "0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && "3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_PDC, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && "".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_PDC, 20271, true, false, false, false, false, "com.sec.android.app.shealth") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_PDC, 20271, true, false, false, true, false, "com.sec.android.gallery3d") == null);
    check("v3.0 ff: Now Suite resolves Now Nudge, PDC, Brief Notif, Ambient Wallpaper in targets only",
        Integer.valueOf(2).equals(Config.resolveFloatingFeature("getInt", Config.FF_FRAMEWORK_NOW_NUDGE, 20271, true, false, false, false, true, "com.samsung.android.smartsuggestions"))
        && "2".equals(Config.resolveFloatingFeature("getString", Config.FF_FRAMEWORK_NOW_NUDGE, 20271, true, false, false, false, true, "com.samsung.android.app.dressroom"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_SYSUI_BRIEF_NOTIF, 20271, true, false, false, false, true, "com.samsung.android.smartsuggestions"))
        && "V7".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_TIME_WEATHER_WALLPAPER, 20271, true, false, false, false, true, "com.samsung.android.app.dressroom"))
        && Boolean.FALSE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, false, true, "com.samsung.android.smartsuggestions"))
        && Config.resolveFloatingFeature("getInt", Config.FF_FRAMEWORK_NOW_NUDGE, 20271, true, false, false, false, false, "com.samsung.android.smartsuggestions") == null);
    check("v3.0 ff: More AI targets resolve AUDIO_INTERPRETER and clear AWESOME_INTEL",
        Integer.valueOf(1).equals(Config.resolveFloatingFeature("getInt", Config.FF_AUDIO_INTERPRETER, 20271, true, false, false, false, false, "com.samsung.android.app.interpreter"))
        && "1".equals(Config.resolveFloatingFeature("getString", Config.FF_AUDIO_INTERPRETER, 20271, true, false, false, false, false, "com.sec.android.app.sbrowser"))
        && "".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, false, false, "com.samsung.android.video"))
        && Config.resolveFloatingFeature("getInt", Config.FF_AUDIO_INTERPRETER, 20271, false, false, false, false, false, "com.samsung.android.app.interpreter") == null);
    check("v3.0 ff: Photo Assist expanded targets (Sketchbook & Photo Remaster) resolve flags",
        Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OBJECT_ERASER, 20271, true, true, false, false, false, "com.samsung.android.app.sketchbook"))
        && "3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, true, false, false, false, "com.samsung.android.photoremasterservice")));
    check("v3.0 sysui ff: 5-arg resolveHeadlineFloatingFeature handles Now Brief & Headline independently",
        Boolean.TRUE.equals(Config.resolveHeadlineFloatingFeature("getBoolean", Config.FF_SYSUI_BRIEF_NOTIF, false, true, 20271))
        && "TRUE".equals(Config.resolveHeadlineFloatingFeature("getString", Config.FF_SYSUI_BRIEF_NOTIF, false, true, 20271))
        && Config.resolveHeadlineFloatingFeature("getInt", Config.FF_AI_VERSION, false, true, 20271) == null
        && Integer.valueOf(20271).equals(Config.resolveHeadlineFloatingFeature("getInt", Config.FF_AI_VERSION, true, false, 20263))
        && Boolean.TRUE.equals(Config.resolveHeadlineFloatingFeature("getBoolean", Config.FF_SYSUI_BRIEF_NOTIF, true, false, 20271))
        && Config.resolveHeadlineFloatingFeature("getBoolean", Config.FF_SYSUI_BRIEF_NOTIF, false, false, 20271) == null);
    check("v3.0 ff: null/empty method or key returns null safely",
        Config.resolveFloatingFeature(null, Config.FF_AI_VERSION, 20271, true, true, true, true, true, "com.sec.android.app.shealth") == null
        && Config.resolveFloatingFeature("getString", null, 20271, true, true, true, true, true, "com.sec.android.app.shealth") == null
        && Config.resolveHeadlineFloatingFeature(null, Config.FF_SYSUI_BRIEF_NOTIF, true, true, 20271) == null);

    // 3. SpoofHooks & SysUiReplyHooks Round 2/#19 hardening
    check("v3.0 spoofhooks: resolveFloatingFeatureArgs handles 1-arg & 2-arg and rejects malformed args",
        Integer.valueOf(20271).equals(SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{Config.FF_AI_VERSION}, 20271, true, false, false, false, false, "com.sec.android.gallery3d"))
        && Integer.valueOf(20271).equals(SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{Config.FF_AI_VERSION, -1}, 20271, true, false, false, false, false, "com.sec.android.gallery3d"))
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", null, 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[0], 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{""}, 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{null}, 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{Integer.valueOf(123)}, 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null
        && SpoofHooks.resolveFloatingFeatureArgs("getInt", new Object[]{Config.FF_AI_VERSION, 1, 2}, 20271, true, true, true, true, true, "com.sec.android.gallery3d") == null);
    java.util.List<String> suitesShealth = SpoofHooks.activeAiSuites("com.sec.android.app.shealth", true, false, false, true, false);
    String summaryLine = SpoofHooks.formatActiveSuitesSummary("com.sec.android.app.shealth", "com.sec.android.app.shealth", true, true, 20271, false, false, true, false);
    check("v3.0 spoofhooks: structured verbose telemetry lists active AI-safe suites",
        suitesShealth.contains("ai_core") && suitesShealth.contains("health_assist") && !suitesShealth.contains("photo_assist")
        && summaryLine.startsWith(SpoofHooks.TELEMETRY_PREFIX + "summary")
        && summaryLine.contains("mode=ai-safe") && summaryLine.contains("health_assist"));
    check("v3.0 sysui: resolveSysUiFloatingFeatureArgs guards 1/2-arg calls cleanly",
        Boolean.TRUE.equals(SysUiReplyHooks.resolveSysUiFloatingFeatureArgs("getBoolean", new Object[]{Config.FF_SYSUI_BRIEF_NOTIF, Boolean.FALSE}, false, true, 20271))
        && Integer.valueOf(20271).equals(SysUiReplyHooks.resolveSysUiFloatingFeatureArgs("getInt", new Object[]{Config.FF_AI_VERSION}, true, false, 20271))
        && SysUiReplyHooks.resolveSysUiFloatingFeatureArgs("getBoolean", new Object[]{""}, true, true, 20271) == null
        && SysUiReplyHooks.resolveSysUiFloatingFeatureArgs("getBoolean", new Object[]{null, Boolean.FALSE}, true, true, 20271) == null
        && SysUiReplyHooks.resolveSysUiFloatingFeatureArgs("getBoolean", new Object[]{"a", "b", "c"}, true, true, 20271) == null);
    SysUiReplyHooks.MAP.clear();
    long mapNow = 100_000L;
    for (int mi = 0; mi < 30; mi++) {
      SysUiReplyHooks.putBounded("k" + mi, new SysUiReplyHooks.St(SysUiPayload.NUDGE_READY, java.util.Collections.singletonList("Hi"), mapNow + 10_000L + mi * 100L), mapNow);
    }
    int cappedSize = SysUiReplyHooks.MAP.size();
    boolean evictedOldest = !SysUiReplyHooks.MAP.containsKey("k0") && SysUiReplyHooks.MAP.containsKey("k29");
    SysUiReplyHooks.pruneMap(mapNow + 50_000L);
    int afterPrune = SysUiReplyHooks.MAP.size();
    SysUiReplyHooks.MAP.clear();
    check("v3.0 sysui: MAP capped to 24 entries, evicts oldest, and prunes expired",
        SysUiReplyHooks.MAX_MAP_ENTRIES == 24 && cappedSize == 24 && evictedOldest && afterPrune == 0);
    check("v3.0 sysui: debounce/throttle & bridge constants prevent broadcast ANR",
        SysUiReplyHooks.INVALIDATE_DEBOUNCE_MS == 150L
        && SysUiReplyHooks.INVALIDATE_MIN_INTERVAL_MS == 500L
        && SysUiBridge.PING_MIN_INTERVAL_MS == 30_000L);
    java.io.File cgTmp = java.io.File.createTempFile("cg_v30_", ".txt");
    try {
      boolean p0 = SysUiCrashGuard.isPausedFile(cgTmp);
      SysUiCrashGuard.recordAndCheckBypass(cgTmp, 10_000L);
      SysUiCrashGuard.recordAndCheckBypass(cgTmp, 15_000L);
      boolean tripped = SysUiCrashGuard.recordAndCheckBypass(cgTmp, 20_000L);
      boolean p1 = SysUiCrashGuard.isPausedFile(cgTmp);
      boolean cleared = SysUiCrashGuard.clearPauseFile(cgTmp);
      boolean p2 = SysUiCrashGuard.isPausedFile(cgTmp);
      check("v3.0 crashguard: isPausedFile detects 3-start loop and clearPauseFile resets cleanly",
          !p0 && tripped && p1 && cleared && !p2);
    } finally {
      cgTmp.delete();
    }

    // 4. GemmaRuntime & SuggestionsConfig #19 RAM/timeout/circuit-breaker guards
    check("v3.0 gemma: RAM threshold 2.2 GB and 60s idle release constants",
        GemmaRuntime.MIN_AVAIL_RAM_BYTES == 2_200_000_000L
        && GemmaRuntime.IDLE_RELEASE_MS == 60_000L);
    check("v3.0 gemma: hasEnoughMemory blocks low RAM and Android lowMemory flag",
        GemmaRuntime.hasEnoughMemory(2_500_000_000L, false)
        && GemmaRuntime.hasEnoughMemory(2_200_000_000L, false)
        && !GemmaRuntime.hasEnoughMemory(1_800_000_000L, false)
        && !GemmaRuntime.hasEnoughMemory(8_000_000_000L, true));
    GemmaRuntime.CircuitBreaker cb = new GemmaRuntime.CircuitBreaker();
    cb.recordFailure(1_000L);
    boolean cbAfter1 = cb.isOpen(1_000L);
    cb.recordFailure(2_000L);
    boolean cbAfter2 = cb.isOpen(2_000L);
    long cbRem = cb.remainingCooldownMs(2_000L);
    boolean cbAfterCooldown = cb.isOpen(2_000L + GemmaRuntime.CircuitBreaker.COOLDOWN_MS + 1L);
    cb.reset();
    check("v3.0 gemma: CircuitBreaker opens for 15 min after 2 consecutive failures and resets cleanly",
        !cbAfter1 && cbAfter2 && cbRem == GemmaRuntime.CircuitBreaker.COOLDOWN_MS
        && !cbAfterCooldown && !cb.isOpen(2_000L));
    GemmaRuntime.CircuitBreaker cb2 = new GemmaRuntime.CircuitBreaker();
    cb2.recordFailure(1_000L);
    cb2.recordSuccess();
    cb2.recordFailure(2_000L);
    check("v3.0 gemma: CircuitBreaker success clears failure streak", !cb2.isOpen(2_000L));
    check("v3.0 suggestions: normalizeBackend handles auto/cpu/gpu and invalid fallback",
        "auto".equals(SuggestionsConfig.D_GEMMA_BACKEND)
        && "auto".equals(SuggestionsConfig.normalizeBackend("auto"))
        && "cpu".equals(SuggestionsConfig.normalizeBackend(" CPU "))
        && "gpu".equals(SuggestionsConfig.normalizeBackend("GPU"))
        && "auto".equals(SuggestionsConfig.normalizeBackend("tpu"))
        && "auto".equals(SuggestionsConfig.normalizeBackend(null)));

    // 5. FloatingFeaturePatchHelper (61 Safe Galaxy AI tags + sep_basic + zip + LF scripts)
    check("v4.6 ffpatch: SAFE_AI_TAGS contains 61 Galaxy AI flags including Stella, 3DPHOTO_GS, framework AI, bargein & Beta 3 tags",
        FloatingFeaturePatchHelper.SAFE_AI_TAGS.size() == 61
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_COMMON_SUPPORT_STELLA"))
        && "20271".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION"))
        && "20271".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AI_VERSION"))
        && "2".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_BIXBY_CONFIG_BARGEIN_FUNCTION"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_GS"))
        && "FALSE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI"))
        && "".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_COMMON_SUPPORT_BIXBY"))
        && "2".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_NOW_NUDGE_VERSION"))
        && "1".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_AUDIO_CONFIG_INTERPRETER"))
        && "{FastScanning_6, SourceSeparator_4, Version_1.3.0}".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_AUDIO_CONFIG_MULTISOURCE_SEPARATOR"))
        && "NPU,unifiedclipper,foundational_segmentation".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_VIDEO_CONFIG_VIDEO_CLIPPING_MODE"))
        && "510".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_SAMSUNG_SEARCH_SEMANTIC_SEARCH_VERSION"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_MSCH_SUPPORT_NLSEARCH"))
        && "5".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_VISION_CONFIG_IMAGE_TRANSLATION_OVERLAY_VERSION"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_AI_BRIEF_FOR_UT"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_MMFW_SUPPORT_VIDEOSERACH"))
        && "RECAP".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_VISION_CONFIG_STORYGEN"))
        && "V1".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_SIP_SUPPORT_EMOJI_SHORTCUT"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_GENAI_SUPPORT_IMAGE_CLIPPER"))
        && "TRUE".equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.get("SEC_FLOATING_FEATURE_AUDIO_SUPPORT_MULTI_DEVICE_SOUND"))
        && !FloatingFeaturePatchHelper.SAFE_AI_TAGS.containsKey("SEC_FLOATING_FEATURE_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE")
        && !FloatingFeaturePatchHelper.SAFE_AI_TAGS.containsKey("SEC_FLOATING_FEATURE_SAIV_DISABLE_NPU_UPSCALER"));
    check("v3.0 ffpatch: malformed or null XML rejected cleanly",
        FloatingFeaturePatchHelper.patchFloatingFeatureXml(null, false) == null
        && FloatingFeaturePatchHelper.patchFloatingFeatureXml("", false) == null
        && FloatingFeaturePatchHelper.patchFloatingFeatureXml("<resources></resources>", false) == null);
    String stockFfXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        + "<SecFloatingFeatureSet>\n"
        + "    <!-- <SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION>10000</SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION> -->\n"
        + "    <SEC_FLOATING_FEATURE_CAMERA_CONFIG_HW_SENSOR>IMX999</SEC_FLOATING_FEATURE_CAMERA_CONFIG_HW_SENSOR>\n"
        + "    <SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION>20250</SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION>\n"
        + "    <SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE>TRUE</SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE>\n"
        + "    <SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY>sep_lite</SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY>\n"
        + "</SecFloatingFeatureSet>\n";
    String patchedSafe = FloatingFeaturePatchHelper.patchFloatingFeatureXml(stockFfXml, false);
    String patchedBoost = FloatingFeaturePatchHelper.patchFloatingFeatureXml(stockFfXml, true);
    check("v3.0 ffpatch: safe mode updates AI tags, preserves hardware tags & sep_lite, ignores comments",
        patchedSafe != null
        && FloatingFeaturePatchHelper.hasPatchedAiFlags(patchedSafe)
        && !FloatingFeaturePatchHelper.hasPatchedAiFlags(stockFfXml)
        && "IMX999".equals(FloatingFeaturePatchHelper.readTagValue(patchedSafe, "SEC_FLOATING_FEATURE_CAMERA_CONFIG_HW_SENSOR"))
        && "20271".equals(FloatingFeaturePatchHelper.readTagValue(patchedSafe, "SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION"))
        && "".equals(FloatingFeaturePatchHelper.readTagValue(patchedSafe, "SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE"))
        && "sep_lite".equals(FloatingFeaturePatchHelper.readTagValue(patchedSafe, FloatingFeaturePatchHelper.SEP_CATEGORY_KEY))
        && !FloatingFeaturePatchHelper.hasSepBasicFlag(patchedSafe)
        && patchedSafe.contains("<!-- <SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION>10000"));
    check("v3.0 ffpatch: includeSepBasic=true adds sep_basic boost while preserving hardware tags",
        patchedBoost != null
        && FloatingFeaturePatchHelper.hasPatchedAiFlags(patchedBoost)
        && FloatingFeaturePatchHelper.hasSepBasicFlag(patchedBoost)
        && "sep_basic".equals(FloatingFeaturePatchHelper.readTagValue(patchedBoost, FloatingFeaturePatchHelper.SEP_CATEGORY_KEY))
        && "IMX999".equals(FloatingFeaturePatchHelper.readTagValue(patchedBoost, "SEC_FLOATING_FEATURE_CAMERA_CONFIG_HW_SENSOR")));
    check("v3.0 ffpatch: isFloatingFeatureBindMounted parses /proc/mounts accurately",
        FloatingFeaturePatchHelper.isFloatingFeatureBindMounted("/dev/block/dm-0 /system/etc/floating_feature.xml ext4 ro 0 0\n")
        && !FloatingFeaturePatchHelper.isFloatingFeatureBindMounted("/dev/block/dm-0 /system/etc/other.xml ext4 ro 0 0\n")
        && !FloatingFeaturePatchHelper.isFloatingFeatureBindMounted(null));
    check("v3.0 ffpatch: PatchStatus shortLabel covers all states",
        new FloatingFeaturePatchHelper.PatchStatus(true, true, true, true, true).shortLabel().contains("sep_basic")
        && new FloatingFeaturePatchHelper.PatchStatus(true, true, false, true, false).shortLabel().contains("live bind-mounted")
        && new FloatingFeaturePatchHelper.PatchStatus(true, true, false, false, false).shortLabel().contains("Active in ROM")
        && new FloatingFeaturePatchHelper.PatchStatus(true, false, false, false, true).shortLabel().contains("Boot module")
        && new FloatingFeaturePatchHelper.PatchStatus(true, false, false, false, false).shortLabel().contains("Ready")
        && new FloatingFeaturePatchHelper.PatchStatus(false, false, false, false, false).shortLabel().contains("not found"));
    byte[] ffZip = FloatingFeaturePatchHelper.buildModuleZipBytes(
        "id=galaxy_ai_floating_feature\n".getBytes(java.nio.charset.StandardCharsets.UTF_8),
        "#!/system/bin/sh\n".getBytes(java.nio.charset.StandardCharsets.UTF_8),
        "#!/system/bin/sh\nINCLUDE_SEP_BASIC=0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    java.util.List<String> ffZipEntries = new java.util.ArrayList<>();
    try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(ffZip))) {
      java.util.zip.ZipEntry ze;
      while ((ze = zis.getNextEntry()) != null) ffZipEntries.add(ze.getName());
    }
    check("v3.0 ffpatch: buildModuleZipBytes emits exact 3 KernelSU/Magisk entries",
        ffZipEntries.equals(java.util.Arrays.asList("module.prop", "customize.sh", "post-fs-data.sh")));

    // 6. CompatChecker v3.0 (Port ROM detection, new categories, diagnostics, auto-setup, summary, companions, scope checklist)
    check("v3.0 compat: expectedAndroidMajorForSdk maps API 30-37 accurately",
        CompatChecker.expectedAndroidMajorForSdk(30) == 11
        && CompatChecker.expectedAndroidMajorForSdk(31) == 12
        && CompatChecker.expectedAndroidMajorForSdk(32) == 12
        && CompatChecker.expectedAndroidMajorForSdk(33) == 13
        && CompatChecker.expectedAndroidMajorForSdk(34) == 14
        && CompatChecker.expectedAndroidMajorForSdk(35) == 15
        && CompatChecker.expectedAndroidMajorForSdk(36) == 16
        && CompatChecker.expectedAndroidMajorForSdk(37) == 17);
    CompatChecker.DeviceSnapshot s26uFull = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0", true, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false);
    CompatChecker.DeviceSnapshot portRomSnap = new CompatChecker.DeviceSnapshot(
        35, 90500, 20250, "6.3.50", "5.0.10.86", null, false, "3.6.23.22",
        true, false, false, false, false,
        "5.9.11.38", "21.5.91.33", null, "2.1.09.19", null,
        null, null, null, null, null, null,
        "2.5.0", 35, "17", true, false, false);
    CompatChecker.DeviceSnapshot oneUi90Snap = new CompatChecker.DeviceSnapshot(
        36, 90000, 20261, "6.2.10", "4.0.0", null, false, "3.6.23.22",
        true, false, false, true, true,
        "5.9.11.38", "21.5.91.33", "1.3.10.25", "2.1.09.19", null,
        "6.30.0", "4.0.1", "2.3.0", null, "7.4.02.1", null,
        null, 36, "16", true, true, true);
    check("v3.0 compat: isOneUi95OrNewer and isPortRomMismatch distinguish genuine 9.5, 9.0, and Port ROMs",
        s26uFull.isOneUi95OrNewer() && !s26uFull.isPortRomMismatch()
        && !oneUi90Snap.isOneUi95OrNewer() && !oneUi90Snap.isPortRomMismatch()
        && !portRomSnap.isOneUi95OrNewer() && portRomSnap.isPortRomMismatch());
    java.util.Map<String, CompatChecker.FeatureStatus> evS26V3 = CompatChecker.evaluate(s26uFull);
    java.util.Map<String, CompatChecker.FeatureStatus> evPortV3 = CompatChecker.evaluate(portRomSnap);
    check("v3.0 compat: evaluate covers Health, Now Suite, More AI, AI XML Patch and blocks Headline on Port ROM",
        evS26V3.get(CompatChecker.CAT_HEALTH_ASSIST).available
        && evS26V3.get(CompatChecker.CAT_NOW_SUITE).available
        && evS26V3.get(CompatChecker.CAT_MORE_AI).available
        && evS26V3.get(CompatChecker.CAT_AI_XML_PATCH).available
        && evS26V3.get(CompatChecker.CAT_HEADLINE).available
        && !evPortV3.get(CompatChecker.CAT_HEADLINE).available
        && !evPortV3.get(CompatChecker.CAT_HEALTH_ASSIST).available
        && !evPortV3.get(CompatChecker.CAT_NOW_SUITE).available);
    java.util.Map<String, Boolean> riskyMap = new java.util.LinkedHashMap<>();
    riskyMap.put("samsung_camera", Boolean.TRUE);
    riskyMap.put("store", Boolean.TRUE);
    riskyMap.put("writing_assist", Boolean.TRUE);
    java.util.List<CompatChecker.DiagnosticTip> diagTips = CompatChecker.diagnoseIssues(
        portRomSnap, true, true, false, false, false, riskyMap, true);
    boolean hasInactiveTip = false, hasPortTip = false, hasLabsTip = false, hasRiskyFix = false, hasMissingComp = false;
    for (CompatChecker.DiagnosticTip tip : diagTips) {
      if (tip.title.contains("inactive")) hasInactiveTip = true;
      if (tip.title.contains("Port ROM")) hasPortTip = true;
      if (tip.title.contains("Galaxy Labs")) hasLabsTip = true;
      if ("fix_risky".equals(tip.actionId)) hasRiskyFix = true;
      if (tip.title.contains("companion")) hasMissingComp = true;
    }
    check("v3.0 compat: diagnoseIssues catches inactive, Port ROM, Galaxy Labs, risky presets (fix_risky), missing companions",
        hasInactiveTip && hasPortTip && hasLabsTip && hasRiskyFix && hasMissingComp);
    java.util.Map<String, Object> autoS26 = CompatChecker.computeAutoSetupPrefs(s26uFull);
    java.util.Map<String, Object> autoPort = CompatChecker.computeAutoSetupPrefs(portRomSnap);
    check("v3.0 compat: computeAutoSetupPrefs enables safe installed features only and never risky/unsupported",
        Boolean.TRUE.equals(autoS26.get(Config.K_ENABLED))
        && Boolean.TRUE.equals(autoS26.get(Config.K_SYSUI_HEADLINE))
        && Boolean.TRUE.equals(autoS26.get(Config.K_HEALTH_ASSIST))
        && Boolean.TRUE.equals(autoS26.get(Config.K_NOW_SUITE))
        && Boolean.FALSE.equals(autoS26.get(Config.K_MODEL_ON))
        && Boolean.FALSE.equals(autoS26.get(Config.K_ANY_SCOPED))
        && Boolean.FALSE.equals(autoS26.get(Config.K_PRESET_PREFIX + "samsung_camera"))
        && Boolean.FALSE.equals(autoS26.get(Config.K_PRESET_PREFIX + "store"))
        && Boolean.FALSE.equals(autoS26.get(Config.K_PRESET_PREFIX + "settings"))
        && Boolean.FALSE.equals(autoPort.get(Config.K_SYSUI_HEADLINE))
        && Boolean.FALSE.equals(autoPort.get(Config.K_HEALTH_ASSIST))
        && Boolean.FALSE.equals(autoPort.get(Config.K_NOW_SUITE)));
    CompatChecker.DeviceSummary sumS26 = CompatChecker.summarizeForDevice(s26uFull);
    CompatChecker.DeviceSummary sumPort = CompatChecker.summarizeForDevice(portRomSnap);
    CompatChecker.DeviceSummary sum90 = CompatChecker.summarizeForDevice(oneUi90Snap);
    CompatChecker.DeviceSummary sum31 = CompatChecker.summarizeForDevice(oui31);
    check("v3.0 compat: summarizeForDevice covers One UI 9.5, One UI 9.0, Port ROM, and SDK 30",
        !sumS26.portRom && sumS26.headline.contains("9.5")
        && sumPort.portRom && sumPort.headline.contains("Port ROM")
        && !sum90.portRom && sum90.headline.contains("9.0")
        && !sum31.portRom && sum31.headline.contains("SDK 30"));
    java.util.List<CompatChecker.CompanionRequirement> compS26 = CompatChecker.companionRequirements(s26uFull);
    java.util.List<CompatChecker.CompanionRequirement> comp90 = CompatChecker.companionRequirements(oneUi90Snap);
    String hbRecS26 = null, hbRec90 = null;
    boolean aiCoreOkS26 = false, aiCoreOk90 = true;
    for (CompatChecker.CompanionRequirement cr : compS26) {
      if ("com.samsung.android.honeyboard".equals(cr.packageName)) hbRecS26 = cr.recommendedVersion;
      if ("com.samsung.android.aicore".equals(cr.packageName)) aiCoreOkS26 = cr.compatibleWithDevice;
    }
    for (CompatChecker.CompanionRequirement cr : comp90) {
      if ("com.samsung.android.honeyboard".equals(cr.packageName)) hbRec90 = cr.recommendedVersion;
      if ("com.samsung.android.aicore".equals(cr.packageName)) aiCoreOk90 = cr.compatibleWithDevice;
    }
    check("v4.3.1 compat: companionRequirements returns 26 SDK-tailored Samsung companion entries",
        compS26.size() == 26 && "5.9.50.10".equals(hbRecS26) && "5.9.11.38+".equals(hbRec90)
        && aiCoreOkS26 && !aiCoreOk90);
    java.util.Set<String> instSet = new java.util.HashSet<>(java.util.Arrays.asList(
        Config.PKG, "com.samsung.android.honeyboard", "com.sec.android.app.shealth"));
    java.util.Set<String> presetSet = new java.util.HashSet<>(java.util.Arrays.asList(
        "writing_assist", "health_assist", "samsung_camera", "settings", "store"));
    java.util.List<CompatChecker.ScopeEntry> scopeList = CompatChecker.buildScopeChecklist(
        instSet, presetSet, true, false, true, false, false, false);
    boolean seenMissing = false, sortedOk = true, hasRiskyInScope = false;
    for (CompatChecker.ScopeEntry se : scopeList) {
      if (!se.installed) seenMissing = true;
      else if (seenMissing) sortedOk = false;
      if ("com.sec.android.app.camera".equals(se.packageName)
          || "com.android.settings".equals(se.packageName)
          || "com.sec.android.app.samsungapps".equals(se.packageName)) {
        hasRiskyInScope = true;
      }
    }
    String scopeTxt = CompatChecker.formatScopeChecklistText(scopeList);
    check("v3.0 compat: buildScopeChecklist sorts installed first, excludes risky apps, and formats copy text",
        !scopeList.isEmpty() && sortedOk && !hasRiskyInScope
        && scopeTxt.contains("[x]") && scopeTxt.contains("[ ]")
        && scopeTxt.contains("com.sec.android.app.shealth"));

    check("compat: report older companion versions without flagging wildcard or grouped guides",
        CompatChecker.belowRecommendation("6.0.03.13", "6.0.04.4+")
        && !CompatChecker.belowRecommendation("6.0.04.4", "6.0.04.4+")
        && !CompatChecker.belowRecommendation("4.2.1", "4.x+")
        && !CompatChecker.belowRecommendation(null, "1.0+")
        && !CompatChecker.belowRecommendation("8/10 installed", "on4.1010+ / on34.1004+"));
    java.util.Set<String> edgePackages = java.util.Set.of(
        "com.samsung.android.app.taskedge", "com.samsung.android.app.clipboardedge");
    java.util.List<CompatChecker.ScopeEntry> edgeRows = CompatChecker.buildScopeChecklist(
        edgePackages, java.util.Set.of("edge_panel"), false, false, false, false, false, false);
    check("compat: recommend only available Edge panels and keep unavailable packages in the skip list",
        edgeRows.stream().filter(e -> e.recommended).count() == 2
        && edgeRows.stream().allMatch(e -> e.recommended == edgePackages.contains(e.packageName))
        && CompatChecker.formatScopeChecklistText(edgeRows).contains("Missing or disabled"));

    // 7. SettingsBackupHelper JSON backup/restore
    java.util.Map<String, Object> bkIn = new java.util.LinkedHashMap<>();
    bkIn.put(Config.K_ENABLED, Boolean.TRUE);
    bkIn.put(Config.K_ONEUI, Integer.valueOf(100000));
    bkIn.put(Config.K_SEP, Integer.valueOf(190000));
    bkIn.put(Config.K_AI_VERSION, Integer.valueOf(20271));
    bkIn.put(Config.K_HEALTH_ASSIST, Boolean.TRUE);
    bkIn.put(Config.K_NOW_SUITE, Boolean.TRUE);
    bkIn.put(Config.K_EDGE_GLOW, Boolean.FALSE);
    bkIn.put(Config.K_FF_SEP_BASIC_BOOST, Boolean.TRUE);
    bkIn.put(Config.K_SYSUI_INLINE_REPLIES, Boolean.TRUE);
    bkIn.put(Config.K_OVERRIDE_PREFIX + CompatChecker.CAT_HEADLINE, Boolean.TRUE);
    bkIn.put(Config.K_PRESET_PREFIX + "health_assist", Boolean.TRUE);
    bkIn.put(Config.K_MODEL, "SM-S958B");
    bkIn.put(Config.K_DEVICE, "m3q");
    bkIn.put("unknown_evil_key", "drop_me");
    String bkJson = SettingsBackupHelper.exportJson(bkIn);
    java.util.Map<String, Object> bkOut = SettingsBackupHelper.parseJson(bkJson);
    check("v3.0 backup: exportJson and parseJson roundtrip all v3.0 keys incl. K_SYSUI_INLINE_REPLIES",
        bkOut != null
        && Boolean.TRUE.equals(bkOut.get(Config.K_HEALTH_ASSIST))
        && Boolean.TRUE.equals(bkOut.get(Config.K_NOW_SUITE))
        && Boolean.FALSE.equals(bkOut.get(Config.K_EDGE_GLOW))
        && Boolean.TRUE.equals(bkOut.get(Config.K_FF_SEP_BASIC_BOOST))
        && Boolean.TRUE.equals(bkOut.get(Config.K_SYSUI_INLINE_REPLIES))
        && Boolean.TRUE.equals(bkOut.get(Config.K_OVERRIDE_PREFIX + CompatChecker.CAT_HEADLINE))
        && Integer.valueOf(20271).equals(bkOut.get(Config.K_AI_VERSION))
        && "m3q".equals(bkOut.get(Config.K_DEVICE))
        && !bkOut.containsKey("unknown_evil_key"));
    java.util.Map<String, Object> dirtyOut = SettingsBackupHelper.parseJson(
        "{\"enabled\":\"notbool\",\"ai_version\":99,\"oneui\":5,\"device\":\"BAD DEV!\",\"model\":\"SM-S958B\",\"health_assist\":true,\"evil\":1}");
    check("v3.0 backup: parseJson drops wrong types, out-of-range values, and unknown keys",
        dirtyOut != null && dirtyOut.size() == 2
        && "SM-S958B".equals(dirtyOut.get(Config.K_MODEL))
        && Boolean.TRUE.equals(dirtyOut.get(Config.K_HEALTH_ASSIST)));
    check("v3.0 backup: parseJson rejects malformed JSON, wrong app, and unsupported formatVersion",
        SettingsBackupHelper.parseJson(null) == null
        && SettingsBackupHelper.parseJson("{bad json") == null
        && SettingsBackupHelper.parseJson("{\"app\":\"com.evil.app\",\"formatVersion\":1,\"settings\":{}}") == null
        && SettingsBackupHelper.parseJson("{\"app\":\"" + Config.PKG + "\",\"formatVersion\":99,\"settings\":{}}") == null);

    // 8. BugReportCollector v3.0 redaction & log filtering
    String sanV3 = BugReportCollector.sanitizeLogLine(
        "call +44 7700 900123 mac AA:BB:CC:DD:EE:FF win C:\\Users\\sam\\file.txt macpath /Users/sam/a.txt ro.serialno=ABCD123456 ai=20271");
    check("v3.0 bugreport: sanitizeLogLine redacts intl phones, MACs, Win/macOS user paths, and serials while keeping 20271",
        !sanV3.contains("7700") && !sanV3.contains("AA:BB:CC") && !sanV3.contains("Users\\sam")
        && !sanV3.contains("/Users/sam") && !sanV3.contains("ABCD123456") && sanV3.contains("20271"));
    java.util.List<String> rawSample = java.util.Arrays.asList(
        "--------- beginning of main",
        "I/OneUI10Spoof: [FeaturesUnlocker] summary pkg=com.sec.android.app.shealth mode=ai-safe",
        "E/AndroidRuntime: FATAL EXCEPTION: main",
        "I/SomeOtherApp: unrelated noise");
    java.util.List<String> fAll = BugReportCollector.filterLogLines(rawSample, "all");
    java.util.List<String> fSpoof = BugReportCollector.filterLogLines(rawSample, "spoof");
    java.util.List<String> fErr = BugReportCollector.filterLogLines(rawSample, "errors");
    check("v3.0 bugreport: filterLogLines supports all, spoof, and errors and strips logcat header",
        fAll.size() == 3 && fSpoof.size() == 1 && fSpoof.get(0).contains("[FeaturesUnlocker]")
        && fErr.size() == 1 && fErr.get(0).contains("FATAL EXCEPTION"));
    java.util.List<String> manyLines = new java.util.ArrayList<>();
    for (int li = 0; li < 260; li++) manyLines.add("I/OneUI10Spoof: line " + li);
    check("v3.0 bugreport: filterLogLines caps output at 200 lines",
        BugReportCollector.filterLogLines(manyLines, "all").size() == 200);

    // 9. RestartHelper v3.0 (19-arg PrefsSnapshot & planForPackages)
    RestartHelper.PrefsSnapshot snapV3Base = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false,
        false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase,
        false, false, false, false);
    RestartHelper.PrefsSnapshot snapV3All = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false,
        false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase,
        true, true, true, true);
    RestartHelper.RestartPlan planV3 = RestartHelper.computePlan(snapV3Base, snapV3All);
    check("v3.0 restart: 19-arg snapshot stops scs, bixby.wakeup, sketchbook, photoremasterservice, shealth, smartsuggestions, dressroom",
        planV3.packagesToForceStop.contains("com.samsung.android.scs")
        && planV3.packagesToForceStop.contains("com.samsung.android.bixby.wakeup")
        && planV3.packagesToForceStop.contains("com.samsung.android.app.sketchbook")
        && planV3.packagesToForceStop.contains("com.samsung.android.photoremasterservice")
        && planV3.packagesToForceStop.contains("com.sec.android.app.shealth")
        && planV3.packagesToForceStop.contains("com.samsung.android.smartsuggestions")
        && planV3.packagesToForceStop.contains("com.samsung.android.app.dressroom")
        && !planV3.needsSystemUiRestart);
    RestartHelper.RestartPlan pfp1 = RestartHelper.planForPackages(java.util.Arrays.asList(
        " com.sec.android.app.shealth ", "com.sec.android.app.shealth", "", null,
        "com.android.systemui", "com.android.settings", Config.PKG, "com.samsung.android.scs"));
    RestartHelper.RestartPlan pfp2 = RestartHelper.planForPackages(
        java.util.Collections.singletonList("com.samsung.android.smartsuggestions"), true);
    check("v3.0 restart: planForPackages deduplicates, filters unsafe/blanks, and honors includeSystemUi",
        pfp1.packagesToForceStop.equals(java.util.Arrays.asList("com.sec.android.app.shealth", "com.samsung.android.scs"))
        && !pfp1.needsSystemUiRestart
        && pfp2.packagesToForceStop.equals(java.util.Collections.singletonList("com.samsung.android.smartsuggestions"))
        && pfp2.needsSystemUiRestart);

    // 10. OneUiStyle Light & Dark palette tokens sanity
    OneUiStyle.Tokens tLight = new OneUiStyle.Tokens(false);
    OneUiStyle.Tokens tDark = new OneUiStyle.Tokens(true);
    check("v3.0 theme: Light and OLED Dark tokens have distinct canvas and readable primary contrast",
        !tLight.dark && tDark.dark && tLight.canvas != tDark.canvas
        && tLight.textPrimary != tLight.canvas && tDark.textPrimary != tDark.canvas);

    // 11. Extra edge-case & idempotency coverage (bringing suite to 269 checks)
    String repatchedSafe = FloatingFeaturePatchHelper.patchFloatingFeatureXml(patchedSafe, false);
    String repatchedNoComments = repatchedSafe.replaceAll("(?s)<!--.*?-->", "");
    int aiVerCount = repatchedNoComments.split("<SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION>", -1).length - 1;
    check("v3.0 ffpatch: patching twice is byte-for-byte idempotent with zero duplicate active tags",
        repatchedSafe != null && repatchedSafe.equals(patchedSafe)
        && FloatingFeaturePatchHelper.hasPatchedAiFlags(repatchedSafe) && aiVerCount == 1);
    String selfCloseXml = "<SecFloatingFeatureSet>\n<SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION/>\n</SecFloatingFeatureSet>";
    String selfClosePatched = FloatingFeaturePatchHelper.patchFloatingFeatureXml(selfCloseXml, false);
    check("v3.0 ffpatch: self-closing AI tag is replaced cleanly in-place",
        selfClosePatched != null && "20271".equals(FloatingFeaturePatchHelper.readTagValue(selfClosePatched, "SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION")));
    java.util.Map<String, Object> autoNull = CompatChecker.computeAutoSetupPrefs(null);
    check("v3.0 compat: computeAutoSetupPrefs(null) returns safe minimal defaults",
        Boolean.TRUE.equals(autoNull.get(Config.K_ENABLED))
        && Boolean.FALSE.equals(autoNull.get(Config.K_SYSUI_HEADLINE))
        && Boolean.FALSE.equals(autoNull.get(Config.K_PRESET_PREFIX + "samsung_camera")));
    CompatChecker.DeviceSummary sumNull = CompatChecker.summarizeForDevice(null);
    check("v3.0 compat: summarizeForDevice(null) handles null safely",
        sumNull != null && !sumNull.portRom && sumNull.availableCount == 0);
    java.util.List<CompatChecker.ScopeEntry> scopeHl = CompatChecker.buildScopeChecklist(
        new java.util.HashSet<>(java.util.Arrays.asList(Config.PKG, "com.android.systemui")),
        java.util.Collections.emptySet(), false, false, false, false, false, true);
    boolean hasSysUiScope = false;
    for (CompatChecker.ScopeEntry se : scopeHl) if ("com.android.systemui".equals(se.packageName) && se.installed) hasSysUiScope = true;
    check("v3.0 compat: buildScopeChecklist includes System UI when Headline is enabled", hasSysUiScope);
    CompatChecker.DeviceSnapshot lagSysUi = new CompatChecker.DeviceSnapshot(
        36, 90000, 20261, null, null, null, false, null,
        true, false, false, true, true,
        null, null, null, null, null,
        null, null, null, null, null, null,
        null, 34, "16", true, false, false);
    check("v3.0 compat: isPortRomMismatch detects systemUiTargetSdk lag (SDK 34 on SDK 36)",
        lagSysUi.isPortRomMismatch());
    String emptyBk = SettingsBackupHelper.exportJson(null);
    check("v3.0 backup: exportJson(null) returns valid parseable empty backup",
        emptyBk != null && SettingsBackupHelper.parseJson(emptyBk) != null && SettingsBackupHelper.parseJson(emptyBk).isEmpty());
    java.util.Map<String, Object> flatBk = SettingsBackupHelper.parseJson("{\"enabled\":false,\"now_suite\":true,\"ai_version\":20271}");
    check("v3.0 backup: parseJson accepts flat settings JSON without wrapper",
        flatBk != null && Boolean.FALSE.equals(flatBk.get(Config.K_ENABLED))
        && Boolean.TRUE.equals(flatBk.get(Config.K_NOW_SUITE))
        && Integer.valueOf(20271).equals(flatBk.get(Config.K_AI_VERSION)));
    check("v3.0 bugreport: sanitizeLogLine handles null safely and preserves version tokens",
        "".equals(BugReportCollector.sanitizeLogLine(null))
        && "OneUI 9.5 AI 20271".equals(BugReportCollector.sanitizeLogLine("OneUI 9.5 AI 20271")));
    GemmaRuntime.CloseGuard cgV3 = new GemmaRuntime.CloseGuard();
    boolean bgOk = cgV3.beginGenerate();
    boolean relDuring = cgV3.requestRelease();
    boolean relBeforeEnd = cgV3.consumeDeferredRelease();
    cgV3.endGenerate();
    boolean relAfterEnd = cgV3.consumeDeferredRelease();
    check("v3.0 gemma: CloseGuard defers release during active generation and consumes after endGenerate",
        bgOk && !relDuring && !relBeforeEnd && relAfterEnd && !cgV3.consumeDeferredRelease());
    check("v3.0 spoofhooks: activeAiSuites covers all 7 suite identifiers across targets",
        SpoofHooks.activeAiSuites("com.samsung.android.app.smartcapture", true, false, false, false, false).contains("ai_select")
        && SpoofHooks.activeAiSuites("com.samsung.android.scs", true, false, true, false, false).contains("writing_transcript")
        && SpoofHooks.activeAiSuites("com.samsung.android.app.sketchbook", true, true, false, false, false).contains("photo_assist")
        && SpoofHooks.activeAiSuites("com.samsung.android.smartsuggestions", true, false, false, false, true).contains("now_suite")
        && SpoofHooks.activeAiSuites("com.samsung.android.app.interpreter", true, false, false, false, false).contains("more_ai"));
    check("v3.0 restart: planForPackages handles null and empty collections cleanly",
        !RestartHelper.planForPackages(null).hasActions()
        && !RestartHelper.planForPackages(java.util.Collections.emptyList()).hasActions());

    // 12. v3.1 OneUiHaptics & SettingsBackupHelper K_HAPTICS
    check("v3.1 haptics: Config.K_HAPTICS defaults to true",
        "haptics".equals(Config.K_HAPTICS) && Config.D_HAPTICS);
    check("v3.1 haptics: fallbackHapticConstant maps TOGGLE_ON/OFF cleanly on API 30-33 vs API 34+",
        OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_ON, 30) == OneUiHaptics.HF_KEYBOARD_TAP
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_ON, 33) == OneUiHaptics.HF_KEYBOARD_TAP
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_ON, 34) == OneUiHaptics.HF_TOGGLE_ON
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_ON, 37) == OneUiHaptics.HF_TOGGLE_ON
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_OFF, 30) == OneUiHaptics.HF_CLOCK_TICK
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_OFF, 33) == OneUiHaptics.HF_CLOCK_TICK
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_OFF, 34) == OneUiHaptics.HF_TOGGLE_OFF
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TOGGLE_OFF, 37) == OneUiHaptics.HF_TOGGLE_OFF);
    check("v3.1 haptics: fallbackHapticConstant maps TAP, TICK, CONFIRM, REJECT, AI_PULSE, and null",
        OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TAP, 37) == OneUiHaptics.HF_KEYBOARD_TAP
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.TICK, 37) == OneUiHaptics.HF_CLOCK_TICK
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.CONFIRM, 30) == OneUiHaptics.HF_CONFIRM
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.REJECT, 30) == OneUiHaptics.HF_REJECT
        && OneUiHaptics.fallbackHapticConstant(OneUiHaptics.Effect.AI_PULSE, 37) == OneUiHaptics.HF_CONFIRM
        && OneUiHaptics.fallbackHapticConstant(null, 37) == OneUiHaptics.HF_KEYBOARD_TAP);
    boolean primSeqValid = true;
    check("Long detail titles can move one or both actions to overflow and main tabs keep them",
        WindowPolicy.toolbarActions(384, 210, 48, true) == 1
        && WindowPolicy.toolbarActions(320, 245, 48, true) == 0
        && WindowPolicy.toolbarActions(480, 210, 48, true) == 2
        && WindowPolicy.toolbarActions(320, 240, 48, false) == 2);
    check("Haptics consolidate repeated touch events but preserve outcomes",
        OneUiHaptics.allowFeedback(OneUiHaptics.Effect.TAP, -1)
        && !OneUiHaptics.allowFeedback(OneUiHaptics.Effect.TAP, 12)
        && !OneUiHaptics.allowFeedback(OneUiHaptics.Effect.TICK, 47)
        && OneUiHaptics.allowFeedback(OneUiHaptics.Effect.TICK, 48)
        && OneUiHaptics.allowFeedback(OneUiHaptics.Effect.REJECT, 7)
        && OneUiHaptics.allowFeedback(OneUiHaptics.Effect.CONFIRM, 5));
    for (OneUiHaptics.Effect ef : OneUiHaptics.Effect.values()) {
        int[] seq = OneUiHaptics.primitiveSequenceFor(ef);
        if (seq == null || seq.length == 0 || (seq.length % 3) != 0) { primSeqValid = false; break; }
        for (int i = 0; i < seq.length; i += 3) {
            int pid = seq[i], scale = seq[i + 1], delay = seq[i + 2];
            boolean validId = (pid == OneUiHaptics.PRIM_CLICK || pid == OneUiHaptics.PRIM_TICK || pid == OneUiHaptics.PRIM_QUICK_RISE);
            if (!validId || scale < 1 || scale > 100 || delay < 0) { primSeqValid = false; break; }
        }
    }
    check("v3.1 haptics: primitiveSequenceFor returns valid API 30+ primitive triples for all 7 effects",
        primSeqValid && OneUiHaptics.primitiveSequenceFor(OneUiHaptics.Effect.AI_PULSE).length == 9
        && OneUiHaptics.primitiveSequenceFor(OneUiHaptics.Effect.CONFIRM).length == 6);
    java.util.Map<String, Object> hapBkIn = new java.util.LinkedHashMap<>();
    hapBkIn.put(Config.K_HAPTICS, Boolean.FALSE);
    java.util.Map<String, Object> hapBkOut = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(hapBkIn));
    java.util.Map<String, Object> hapBkOn = SettingsBackupHelper.parseJson("{\"haptics\":true}");
    check("v3.1 haptics: SettingsBackupHelper preserves K_HAPTICS false and true",
        hapBkOut != null && Boolean.FALSE.equals(hapBkOut.get(Config.K_HAPTICS))
        && hapBkOn != null && Boolean.TRUE.equals(hapBkOn.get(Config.K_HAPTICS)));
    check("v3.1 targets: callassistant, incallui, and rubin.app are registered in AI-safe presets & matchers",
        Config.isMoreAiTarget("com.samsung.android.callassistant")
        && Config.isMoreAiTarget("com.samsung.android.incallui")
        && Config.isNowSuiteTarget("com.samsung.android.rubin.app")
        && Config.shouldSkipVersionSpoof("com.samsung.android.callassistant")
        && Config.shouldSkipVersionSpoof("com.samsung.android.incallui")
        && Config.shouldSkipVersionSpoof("com.samsung.android.rubin.app")
        && "galaxy_ai_more".equals(Config.presetFor("com.samsung.android.callassistant"))
        && "galaxy_ai_more".equals(Config.presetFor("com.samsung.android.incallui"))
        && "now_suite".equals(Config.presetFor("com.samsung.android.rubin.app")));
    check("v3.1 ff: More AI targets resolve Call Assist, Audio Eraser separator, and Video Clipping mode",
        "0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, false, false, false, "com.samsung.android.callassistant"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, false, false, false, "com.samsung.android.incallui"))
        && "{FastScanning_6, SourceSeparator_4, Version_1.3.0}".equals(Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, false, false, false, "com.samsung.android.video"))
        && "NPU,unifiedclipper,foundational_segmentation".equals(Config.resolveFloatingFeature("getString", Config.FF_VIDEO_CLIPPING_MODE, 20271, true, false, false, false, false, "com.sec.android.app.vepreload")));

    // 13. v3.2 Galaxy A-series AWESOME_INTELLIGENCE getInt fix, Ask Bixby 3-gate diagnostics, sep_lite, and scope completeness
    check("v3.2 ff: AWESOME_INTELLIGENCE getInt returns 0 across all 4 suites",
        Integer.valueOf(0).equals(Config.resolveFloatingFeature("getInt", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, true, false, false, "com.samsung.android.bixby.agent"))
        && Integer.valueOf(0).equals(Config.resolveFloatingFeature("getInt", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && Integer.valueOf(0).equals(Config.resolveFloatingFeature("getInt", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, false, true, "com.samsung.android.smartsuggestions"))
        && Integer.valueOf(0).equals(Config.resolveFloatingFeature("getInt", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, false, false, "com.samsung.android.callassistant")));

    check("v3.2 bugreport: classifyInstallTier distinguishes priv-app, updated priv-app, system/app, and user /data/app",
        "system/priv-app".equals(BugReportCollector.classifyInstallTier(android.content.pm.ApplicationInfo.FLAG_SYSTEM, "/system/priv-app/Bixby/Bixby.apk"))
        && "system/priv-app (updated)".equals(BugReportCollector.classifyInstallTier(android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP, "/data/app/~~abc/com.samsung.android.bixby.agent/base.apk"))
        && "system/app".equals(BugReportCollector.classifyInstallTier(android.content.pm.ApplicationInfo.FLAG_SYSTEM, "/system/app/Sample/Sample.apk"))
        && "user /data/app (missing priv-app permissions)".equals(BugReportCollector.classifyInstallTier(0, "/data/app/~~xyz/com.samsung.android.bixby.agent/base.apk")));

    String gateSummary = BugReportCollector.summarizeAskBixbyGate(
        20263, false, "sep_lite_new", "user /data/app (missing priv-app permissions)",
        true, true, true, false, true);
    check("v3.2 bugreport: summarizeAskBixbyGate formats Gate 1, Gate 2, Gate 3, sep_lite_new, and DENIED grant",
        gateSummary.contains("[Ask Bixby 3-Gate Diagnostics]")
        && gateSummary.contains("Gate 1 (AI_VERSION >= 20271): real=20263")
        && gateSummary.contains("Gate 2 (Bixby install tier): user /data/app")
        && gateSummary.contains("LAUNCH_BIXBY_VOICE=DENIED")
        && gateSummary.contains("READ_PUBLIC_SETTINGS=GRANTED")
        && gateSummary.contains("sep_lite_new -> A-series sep_lite detected"));

    check("v3.2 compat: isSepLiteCategory matches sep_lite and sep_lite_new only",
        CompatChecker.isSepLiteCategory("sep_lite")
        && CompatChecker.isSepLiteCategory("sep_lite_new")
        && CompatChecker.isSepLiteCategory("  SEP_LITE_NEW  ")
        && !CompatChecker.isSepLiteCategory("sep_basic")
        && !CompatChecker.isSepLiteCategory("")
        && !CompatChecker.isSepLiteCategory(null));

    CompatChecker.DeviceSnapshot snapSepLiteUnpatched = new CompatChecker.DeviceSnapshot(
        37, 90000, 20263, "6.3.50", "5.0.10.86", "1.0.00.51", false, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.1.3.005", "6.0.00.13", "4.1.50.0", "1.3.74", "7.4.02.1", "3.0.10.38",
        null, 37, "17", true, false, false, "sep_lite_new");
    CompatChecker.DeviceSnapshot snapSepLiteMounted = new CompatChecker.DeviceSnapshot(
        37, 90000, 20271, "6.3.50", "5.0.10.86", "1.0.00.51", false, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.1.3.005", "6.0.00.13", "4.1.50.0", "1.3.74", "7.4.02.1", "3.0.10.38",
        null, 37, "17", true, true, true, "sep_lite_new");
    CompatChecker.DeviceSnapshot snapSepBasic = new CompatChecker.DeviceSnapshot(
        37, 90500, 20271, "6.3.50", "5.0.10.86", "1.0.00.51", false, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.1.3.005", "6.0.00.13", "4.1.50.0", "1.3.74", "7.4.02.1", "3.0.10.38",
        null, 37, "17", true, false, false, "sep_basic");
    java.util.List<CompatChecker.DiagnosticTip> tipsSepLite = CompatChecker.diagnoseIssues(
        snapSepLiteUnpatched, true, true, true, true, true, java.util.Collections.emptyMap(), false);
    java.util.List<CompatChecker.DiagnosticTip> tipsSepMounted = CompatChecker.diagnoseIssues(
        snapSepLiteMounted, true, true, true, true, true, java.util.Collections.emptyMap(), false);
    boolean hasSepLiteTip = false, hasMountedSepLiteTip = false;
    for (CompatChecker.DiagnosticTip tip : tipsSepLite) {
      if (tip.title != null && tip.title.contains("sep_lite_new")) hasSepLiteTip = true;
    }
    for (CompatChecker.DiagnosticTip tip : tipsSepMounted) {
      if (tip.title != null && tip.title.contains("sep_lite_new")) hasMountedSepLiteTip = true;
    }
    check("v3.2 compat: diagnoseIssues warns on unpatched sep_lite_new and clears once XML mounted",
        hasSepLiteTip && !hasMountedSepLiteTip);

    java.util.Map<String, Object> autoSepLite = CompatChecker.computeAutoSetupPrefs(snapSepLiteUnpatched);
    java.util.Map<String, Object> autoSepBasic = CompatChecker.computeAutoSetupPrefs(snapSepBasic);
    check("v3.2 compat: automatic setup never selects a system XML boost",
        !autoSepLite.containsKey(Config.K_FF_SEP_BASIC_BOOST)
        && !autoSepBasic.containsKey(Config.K_FF_SEP_BASIC_BOOST));

    java.util.Set<String> v32Inst = new java.util.HashSet<>(java.util.Arrays.asList(
        "com.samsung.android.rubin.app", "com.samsung.android.callassistant", "com.samsung.android.incallui"));
    java.util.Set<String> v32Presets = new java.util.HashSet<>(java.util.Arrays.asList("now_suite", "galaxy_ai_more"));
    java.util.List<CompatChecker.ScopeEntry> v32Scope = CompatChecker.buildScopeChecklist(
        v32Inst, v32Presets, false, false, false, true, true, false);
    boolean hasRubin = false, hasCallAssist = false, hasInCall = false;
    for (CompatChecker.ScopeEntry se : v32Scope) {
      if ("com.samsung.android.rubin.app".equals(se.packageName) && se.installed) hasRubin = true;
      if ("com.samsung.android.callassistant".equals(se.packageName) && se.installed) hasCallAssist = true;
      if ("com.samsung.android.incallui".equals(se.packageName) && se.installed) hasInCall = true;
    }
    check("v3.2 compat: buildScopeChecklist includes rubin.app, callassistant, and incallui",
        hasRubin && hasCallAssist && hasInCall);

    // 14. v3.3 Now Suite flags, Health Assist offline LLM, VoiceNote multisource separator, IncFS safeguard, and v3.3 ZIP name
    String[] nowSuitePkgs = {
        "com.samsung.android.smartsuggestions",
        "com.samsung.android.app.dressroom",
        "com.samsung.android.rubin.app"
    };
    boolean nowSuiteNewFlagsOk = true;
    boolean nowSuiteOffOk = true;
    for (String np : nowSuitePkgs) {
      // Verify Now Suite branch directly (aiVersionOn=false, nowSuiteOn=true) and with aiVersionOn=true
      if (!"0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, false, false, false, false, true, np))
          || !"3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, false, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, false, false, false, false, true, np))
          || !"TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, false, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_GENAI, 20271, false, false, false, false, true, np))
          || !"TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SUPPORT_GENAI, 20271, false, false, false, false, true, np))
          || !"sep_basic".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, false, false, false, false, true, np))
          || !"0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, false, false, true, np))
          || !"3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, true, np))
          || !"TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_GENAI, 20271, true, false, false, false, true, np))
          || !"TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SUPPORT_GENAI, 20271, true, false, false, false, true, np))
          || !"sep_basic".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, true, false, false, false, true, np))
          || !Integer.valueOf(2).equals(Config.resolveFloatingFeature("getInt", Config.FF_FRAMEWORK_NOW_NUDGE, 20271, true, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_PDC, 20271, true, false, false, false, true, np))
          || !Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_SYSUI_BRIEF_NOTIF, 20271, true, false, false, false, true, np))
          || !"V7".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_TIME_WEATHER_WALLPAPER, 20271, true, false, false, false, true, np))
          || !"".equals(Config.resolveFloatingFeature("getString", Config.FF_COMMON_AWESOME_INTEL, 20271, true, false, false, false, true, np))) {
        nowSuiteNewFlagsOk = false;
      }
      // Negative check when nowSuiteOn=false (both aiVersionOn=false and aiVersionOn=true)
      if (Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_GENAI, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_COMMON_SUPPORT_GENAI, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, false, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, false, np) != null
          || Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, true, false, false, false, false, np) != null) {
        nowSuiteOffOk = false;
      }
    }
    check("v3.3 now_suite: all 3 targets resolve all 5 new flags and keep existing Now Suite keys", nowSuiteNewFlagsOk);
    check("v3.3 now_suite: nowSuiteOn=false returns null across all 3 targets", nowSuiteOffOk);
    check("v3.3 now_suite: non-Now-Suite package does not receive Now Suite flags",
        Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, false, false, false, false, true, "com.sec.android.gallery3d") == null
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, false, false, false, false, true, "com.sec.android.gallery3d") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, false, false, false, false, true, "com.sec.android.gallery3d") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_GENAI, 20271, false, false, false, false, true, "com.sec.android.gallery3d") == null
        && Config.resolveFloatingFeature("getString", Config.FF_COMMON_SEP_CATEGORY, 20271, false, false, false, false, true, "com.sec.android.gallery3d") == null);

    check("v3.3 health_assist: shealth resolves OFFLINE_LANGUAGEMODEL bool+str when enabled",
        Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && "TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, true, false, "com.sec.android.app.shealth"))
        && Config.resolveFloatingFeature("getInt", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, true, false, "com.sec.android.app.shealth") == null);
    check("v3.3 health_assist: healthAssistOn=false returns null for OFFLINE_LANGUAGEMODEL in shealth",
        Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, false, "com.sec.android.app.shealth") == null
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, false, false, false, "com.sec.android.app.shealth") == null);

    check("v3.3 voicenote: AUDIO_CONFIG_MULTISOURCE_SEPARATOR returns exact value when aiAssistOn=true",
        "{FastScanning_6, SourceSeparator_4, Version_1.3.0}".equals(
            Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.sec.android.app.voicenote"))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.sec.android.app.voicenote") == null
        && Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, false, false, false, "com.sec.android.app.voicenote") == null);
    check("v3.3 voicenote: AUDIO_CONFIG_MULTISOURCE_SEPARATOR is null on honeyboard and other AI Assist targets",
        Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.samsung.android.honeyboard") == null
        && Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.samsung.android.intellivoiceservice") == null
        && Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.samsung.android.scs") == null
        && Config.resolveFloatingFeature("getString", Config.FF_AUDIO_MULTISOURCE_SEPARATOR, 20271, true, false, true, false, false, "com.samsung.android.bixby.agent") == null);

    String incFsMountInfo =
        "101 1 254:0 / / ext4 ro,relatime shared:1 - ext4 /dev/block/dm-0 ro\n"
        + "202 101 259:3 / /data rw,nosuid,nodev,noatime shared:12 - f2fs /dev/block/sda42 rw\n"
        + "303 202 0:98 / /data/app/~~abc123/uk.localresearch.oneuimodule2-xyz987 ro,nosuid,nodev shared:45 master:7 - incremental-fs /data/incremental/MT_data_app_vmdl123/mount ro,read_timeout_ms=10000\n"
        + "304 202 0:99 / /data/app/~~other/com.other.pkg-111 ro,nosuid,nodev shared:46 - incremental-fs /data/incremental/MT_other/mount ro\n"
        + "305 202 0:100 / /data/app/with\\040space/pkg ro,nosuid shared:47 - incremental-fs /data/incremental/MT_space/mount ro\n";
    String f2fsOnlyMountInfo =
        "101 1 254:0 / / ext4 ro,relatime shared:1 - ext4 /dev/block/dm-0 ro\n"
        + "202 101 259:3 / /data rw,nosuid,nodev,noatime shared:12 - f2fs /dev/block/sda42 rw\n";
    check("v3.3 incfs: isIncrementalFsMount detects IncFS mount with optional tags before separator",
        CompatChecker.isIncrementalFsMount("/data/app/~~abc123/uk.localresearch.oneuimodule2-xyz987/base.apk", incFsMountInfo)
        && CompatChecker.isIncrementalFsMount("/data/app/~~abc123/uk.localresearch.oneuimodule2-xyz987", incFsMountInfo)
        && CompatChecker.isIncrementalFsMount("/data/app/with space/pkg/base.apk", incFsMountInfo));
    check("v3.3 incfs: isIncrementalFsMount returns false on f2fs mount",
        !CompatChecker.isIncrementalFsMount("/data/app/~~abc123/uk.localresearch.oneuimodule2-xyz987/base.apk", f2fsOnlyMountInfo));
    check("v3.3 incfs: isIncrementalFsMount returns false when IncFS belongs to another package or prefix collision",
        !CompatChecker.isIncrementalFsMount("/data/app/~~mine/uk.localresearch.oneuimodule2-999/base.apk", incFsMountInfo)
        && !CompatChecker.isIncrementalFsMount("/data/app/~~abc123/uk.localresearch.oneuimodule2-xyz9872/base.apk", incFsMountInfo));
    check("v3.3 incfs: isIncrementalFsMount returns false on null, empty, relative, or malformed input",
        !CompatChecker.isIncrementalFsMount(null, incFsMountInfo)
        && !CompatChecker.isIncrementalFsMount("/data/app/x/base.apk", null)
        && !CompatChecker.isIncrementalFsMount("", incFsMountInfo)
        && !CompatChecker.isIncrementalFsMount("/data/app/x/base.apk", "")
        && !CompatChecker.isIncrementalFsMount("relative/path/base.apk", incFsMountInfo)
        && !CompatChecker.isIncrementalFsMount("/data/app/x/base.apk", "malformed line\n1 2 3 4\n10 1 0:1 / /data/app/x ro -\n"));

    CompatChecker.DeviceSnapshot snapIncFsInactive = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0.00.52", true, "3.9.10.15",
        true, false, false, true, false,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false, "sep_basic", true);
    CompatChecker.DeviceSnapshot snapIncFsActive = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0.00.52", true, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false, "sep_basic", true);
    CompatChecker.DeviceSnapshot snapStdInactive = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0.00.52", true, "3.9.10.15",
        true, false, false, true, false,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false, "sep_basic", false);
    CompatChecker.DeviceSnapshot snapStdActive = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0.00.52", true, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false, "sep_basic", false);
    java.util.List<CompatChecker.DiagnosticTip> tipsIncFsInactive = CompatChecker.diagnoseIssues(
        snapIncFsInactive, true, false, false, false, false, java.util.Collections.emptyMap(), false);
    java.util.List<CompatChecker.DiagnosticTip> tipsIncFsActive = CompatChecker.diagnoseIssues(
        snapIncFsActive, true, false, false, false, false, java.util.Collections.emptyMap(), false);
    java.util.List<CompatChecker.DiagnosticTip> tipsStdInactive = CompatChecker.diagnoseIssues(
        snapStdInactive, true, false, false, false, false, java.util.Collections.emptyMap(), false);
    java.util.List<CompatChecker.DiagnosticTip> tipsStdActive = CompatChecker.diagnoseIssues(
        snapStdActive, true, false, false, false, false, java.util.Collections.emptyMap(), false);
    boolean incFsErrorFirst = !tipsIncFsInactive.isEmpty()
        && "error".equals(tipsIncFsInactive.get(0).severity)
        && tipsIncFsInactive.get(0).title != null
        && tipsIncFsInactive.get(0).title.toLowerCase(java.util.Locale.ROOT).contains("incremental-fs")
        && tipsIncFsInactive.get(0).detail != null
        && tipsIncFsInactive.get(0).detail.contains("--no-incremental");
    boolean incFsNoDupInactive = true;
    for (CompatChecker.DiagnosticTip tip : tipsIncFsInactive) {
      if (tip.title != null && tip.title.contains("inactive")) incFsNoDupInactive = false;
    }
    boolean incFsActiveHasTip = false;
    for (CompatChecker.DiagnosticTip tip : tipsIncFsActive) {
      if (tip.title != null && tip.title.toLowerCase(java.util.Locale.ROOT).contains("incremental-fs")) incFsActiveHasTip = true;
    }
    boolean stdInactiveHasIncFs = false, stdInactiveHasNormal = false;
    for (CompatChecker.DiagnosticTip tip : tipsStdInactive) {
      if (tip.title != null && tip.title.toLowerCase(java.util.Locale.ROOT).contains("incremental-fs")) stdInactiveHasIncFs = true;
      if (tip.title != null && tip.title.contains("inactive") && "error".equals(tip.severity)) stdInactiveHasNormal = true;
    }
    boolean stdActiveHasIncFs = false;
    for (CompatChecker.DiagnosticTip tip : tipsStdActive) {
      if (tip.title != null && tip.title.toLowerCase(java.util.Locale.ROOT).contains("incremental-fs")) stdActiveHasIncFs = true;
    }
    check("v3.3 incfs: diagnoseIssues emits primary incremental-fs error tip when !moduleActive && apkOnIncrementalFs",
        incFsErrorFirst && incFsNoDupInactive);
    check("v3.3 incfs: diagnoseIssues omits incremental-fs tip when moduleActive=true or !apkOnIncrementalFs",
        !incFsActiveHasTip && !stdInactiveHasIncFs && stdInactiveHasNormal && !stdActiveHasIncFs);

    check("v4.0 ffpatch: ZIP_FILENAME equals GalaxyAI-FloatingFeature-Fix-v4.0.zip",
        "GalaxyAI-FloatingFeature-Fix-v4.0.zip".equals(FloatingFeaturePatchHelper.ZIP_FILENAME));
    check("v4.0 ota: version 4.0 supersedes 3.3 and matches v4.0 tag",
        UpdateChecker.isNewer("3.3", "v4.0")
        && !UpdateChecker.isNewer("4.0", "v4.0")
        && UpdateChecker.compareVersions("4.0", "3.3") > 0);
    UpdateChecker.ReleaseInfo v40Rel = UpdateChecker.parseReleaseJson(
        "{\"tag_name\":\"v4.0\",\"draft\":false,\"prerelease\":false,\"assets\":[{\"name\":\"oneuimodule2-v4.0.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/download/v4.0/oneuimodule2-v4.0.apk\"}]}");
    check("v4.0 ota: parseReleaseJson extracts v4.0 APK download url",
        v40Rel != null && "v4.0".equals(v40Rel.tagName)
        && v40Rel.apkDownloadUrl != null && v40Rel.apkDownloadUrl.endsWith("oneuimodule2-v4.0.apk"));

    // 15. v4.0 UpdateChecker repo-rename (Features-Unlocker) & HTTP 301/302/303/307/308 redirect checks
    check("v4.0 ota: isAllowedReleaseUrl accepts legacy and renamed Features-Unlocker repos only",
        UpdateChecker.isAllowedReleaseUrl("https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/download/v4.0/oneuimodule2-v4.0.apk")
        && UpdateChecker.isAllowedReleaseUrl("https://github.com/FranklyCreative/Features-Unlocker/releases/download/v4.0/oneuimodule2-v4.0.apk")
        && !UpdateChecker.isAllowedReleaseUrl("https://github.com/EvilOrg/Features-Unlocker/releases/download/v4.0/oneuimodule2-v4.0.apk")
        && !UpdateChecker.isAllowedReleaseUrl("http://github.com/FranklyCreative/Features-Unlocker/releases/latest")
        && !UpdateChecker.isAllowedReleaseUrl(null));
    UpdateChecker.ReleaseInfo renamedRel = UpdateChecker.parseReleaseJson(
        "{\"tag_name\":\"v4.1\",\"name\":\"Features Unlocker v4.1\",\"draft\":false,\"prerelease\":false,"
        + "\"html_url\":\"https://github.com/FranklyCreative/Features-Unlocker/releases/tag/v4.1\","
        + "\"assets\":[{\"name\":\"FeaturesUnlocker-v4.1.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/Features-Unlocker/releases/download/v4.1/FeaturesUnlocker-v4.1.apk\"},"
        + "{\"name\":\"One-UI-version-check-v2.0.apk\",\"browser_download_url\":\"https://github.com/FranklyCreative/Features-Unlocker/releases/download/v4.1/One-UI-version-check-v2.0.apk\"}]}");
    check("v4.0 ota: parseReleaseJson keeps htmlUrl and APK assets after repo rename to Features-Unlocker",
        renamedRel != null
        && "https://github.com/FranklyCreative/Features-Unlocker/releases/tag/v4.1".equals(renamedRel.htmlUrl)
        && "https://github.com/FranklyCreative/Features-Unlocker/releases/download/v4.1/FeaturesUnlocker-v4.1.apk".equals(renamedRel.apkDownloadUrl)
        && "https://github.com/FranklyCreative/Features-Unlocker/releases/download/v4.1/One-UI-version-check-v2.0.apk".equals(renamedRel.testApkDownloadUrl));
    java.net.URL apiBase = new java.net.URL(Config.URL_LATEST_RELEASE_API);
    java.net.URL redirRenamed = UpdateChecker.resolveAllowedRedirect(apiBase, "https://api.github.com/repos/FranklyCreative/Features-Unlocker/releases/latest");
    java.net.URL redirRelative = UpdateChecker.resolveAllowedRedirect(apiBase, "/repositories/12345/releases/latest");
    java.net.URL redirCdn = UpdateChecker.resolveAllowedRedirect(apiBase, "https://release-assets.githubusercontent.com/github-production-release-asset/foo");
    check("v4.0 ota: manual redirect helper handles 301/302/303/307/308 and enforces HTTPS GitHub host allowlist",
        UpdateChecker.isRedirectStatus(301) && UpdateChecker.isRedirectStatus(302)
        && UpdateChecker.isRedirectStatus(303) && UpdateChecker.isRedirectStatus(307)
        && UpdateChecker.isRedirectStatus(308) && !UpdateChecker.isRedirectStatus(200) && !UpdateChecker.isRedirectStatus(404)
        && redirRenamed != null && "api.github.com".equals(redirRenamed.getHost())
        && redirRelative != null && "/repositories/12345/releases/latest".equals(redirRelative.getPath())
        && redirCdn != null && redirCdn.getHost().endsWith(".githubusercontent.com")
        && UpdateChecker.resolveAllowedRedirect(apiBase, "http://api.github.com/repos/FranklyCreative/Features-Unlocker/releases/latest") == null
        && UpdateChecker.resolveAllowedRedirect(apiBase, "https://evil.example/releases/latest") == null
        && UpdateChecker.resolveAllowedRedirect(apiBase, "https://user:pass@github.com/FranklyCreative/Features-Unlocker") == null);

    // 16. v4.0 CrashReporter privacy sanitization, stack hash deduplication, and bounded JSON payload
    String rawDirtyStack = "java.lang.IllegalStateException: Failed for sam.user@example.com from 192.168.1.42 "
        + "ipv6 2001:db8:85a3:0:0:8a2e:370:7334 mac AA:BB:CC:DD:EE:FF win C:\\Users\\sam\\secret.txt "
        + "unix /data/user/0/uk.localresearch.oneuimodule2/cache/foo.txt ro.serialno=R5CX999999A "
        + "Bearer=tok_abc123 phone +44 7700 900123 id=9876543210\n"
        + "android.text=Private chat message from Sam\n"
        + "\tat uk.localresearch.oneuimodule2.SettingsActivity.onCreate(SettingsActivity.java:142)\n"
        + "\tat android.app.Activity.performCreate(Activity.java:9001)";
    String cleanCrashStack = CrashReporter.sanitizeStackTrace(rawDirtyStack);
    check("v4.0 crash: sanitizeStackTrace redacts emails, IPs, MACs, Win/Android paths, serials, tokens, phones, and notif text",
        !cleanCrashStack.contains("sam.user@example.com")
        && !cleanCrashStack.contains("192.168.1.42")
        && !cleanCrashStack.contains("2001:db8")
        && !cleanCrashStack.contains("AA:BB:CC:DD:EE:FF")
        && !cleanCrashStack.contains("Users\\sam")
        && !cleanCrashStack.contains("/data/user/0")
        && !cleanCrashStack.contains("R5CX999999A")
        && !cleanCrashStack.contains("tok_abc123")
        && !cleanCrashStack.contains("7700")
        && !cleanCrashStack.contains("9876543210")
        && !cleanCrashStack.contains("Private chat message")
        && cleanCrashStack.contains("IllegalStateException")
        && cleanCrashStack.contains("SettingsActivity.onCreate"));
    String stackA = "java.lang.NullPointerException: obj@1a2b3c4d null\n\tat uk.localresearch.oneuimodule2.HomeFragment.refreshUi(HomeFragment.java:42)";
    String stackB = "java.lang.NullPointerException: obj@9f8e7d6c null\n\tat uk.localresearch.oneuimodule2.HomeFragment.refreshUi(HomeFragment.java:42)";
    String stackC = "java.lang.IllegalArgumentException: bad arg\n\tat uk.localresearch.oneuimodule2.ToolsPrefsFragment.buildPreferences(ToolsPrefsFragment.java:25)";
    String hashA = CrashReporter.computeStackHash(CrashReporter.sanitizeStackTrace(stackA));
    String hashB = CrashReporter.computeStackHash(CrashReporter.sanitizeStackTrace(stackB));
    String hashC = CrashReporter.computeStackHash(CrashReporter.sanitizeStackTrace(stackC));
    check("v4.0 crash: computeStackHash is 64-hex SHA-256, stable across object hex ids, and distinct across crashes",
        hashA.matches("[a-f0-9]{64}") && hashA.equals(hashB) && !hashA.equals(hashC));
    String hugeRaw = rawDirtyStack + "\n" + "x".repeat(25000);
    String crashJson = CrashReporter.buildCrashPayloadJson(
        "4.0", 27L, "play", 37, 90500, "SM-S948B", hugeRaw, true);
    org.json.JSONObject cj = new org.json.JSONObject(crashJson);
    check("v4.0 crash: buildCrashPayloadJson includes all 9 required fields, stays <=16KB, and leaks zero PII",
        crashJson.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= CrashReporter.MAX_PAYLOAD_BYTES
        && "4.0".equals(cj.getString("appVersion"))
        && cj.getLong("versionCode") == 27L
        && "play".equals(cj.getString("flavor"))
        && cj.getInt("sdkInt") == 37
        && cj.getInt("oneUiInt") == 90500
        && "SM-S948B".equals(cj.getString("model"))
        && cj.getString("stackHash").matches("[a-f0-9]{64}")
        && cj.getBoolean("sysUiGuardTriggered")
        && !crashJson.contains("sam.user@example.com")
        && !crashJson.contains("192.168.1.42")
        && !crashJson.contains("R5CX999999A"));
    check("v4.0 crash: endpoint validator enforces HTTPS without credentials and backup preserves K_AUTO_CRASH_REPORTS + Play pkg",
        CrashReporter.isValidHttpsEndpoint("https://features-unlocker-crash-worker.example.workers.dev/report")
        && !CrashReporter.isValidHttpsEndpoint("http://features-unlocker-crash-worker.example.workers.dev/report")
        && !CrashReporter.isValidHttpsEndpoint("https://user:pass@example.workers.dev/report")
        && !CrashReporter.isValidHttpsEndpoint("")
        && !Config.D_AUTO_CRASH_REPORTS
        && Boolean.TRUE.equals(SettingsBackupHelper.parseJson("{\"app\":\"com.frankonedigital.featuresunlocker\",\"formatVersion\":1,\"settings\":{\"auto_crash_reports\":true}}").get(Config.K_AUTO_CRASH_REPORTS)));

    // 17. v4.0 Personal Data Intelligence (7.4.02.9+), Personal Agent Core (PAC 1.0.00.75+), & My Collection (1.0.00.60+)
    check("v4.0 pdi: PAC and My Collection are AI-safe, Now Suite targets, and in now_suite preset",
        Config.shouldSkipVersionSpoof("com.samsung.android.pac")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.memory")
        && Config.isNowSuiteTarget("com.samsung.android.pac")
        && Config.isNowSuiteTarget("com.samsung.android.app.memory")
        && "now_suite".equals(Config.presetFor("com.samsung.android.pac"))
        && "now_suite".equals(Config.presetFor("com.samsung.android.app.memory")));
    String[] pdiTargets = {
        "com.samsung.android.smartsuggestions",
        "com.samsung.android.pac",
        "com.samsung.android.app.memory"
    };
    boolean pdiFlagsOk = true;
    for (String pkg : pdiTargets) {
      if (!Integer.valueOf(510).equals(Config.resolveFloatingFeature("getInt", Config.FF_SAMSUNG_SEARCH_SEMANTIC_VERSION, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!"510".equals(Config.resolveFloatingFeature("getString", Config.FF_SAMSUNG_SEARCH_SEMANTIC_VERSION, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_MSCH_NLSEARCH, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!"TRUE".equals(Config.resolveFloatingFeature("getString", Config.FF_MSCH_NLSEARCH, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!Integer.valueOf(5).equals(Config.resolveFloatingFeature("getInt", Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!"5".equals(Config.resolveFloatingFeature("getString", Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_C2PA, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!"NPU,unifiedclipper,foundational_segmentation".equals(Config.resolveFloatingFeature("getString", Config.FF_VIDEO_CLIPPING_MODE, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!"0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
      if (!Integer.valueOf(2).equals(Config.resolveFloatingFeature("getInt", Config.FF_FRAMEWORK_NOW_NUDGE, 20271, true, false, false, false, true, pkg))) pdiFlagsOk = false;
    }
    check("v4.0 pdi: Now Suite resolves semantic search 510, NLSearch, overlay 5, C2PA, AI agent, and video clipping for PDI/PAC/My Collection",
        pdiFlagsOk
        && Integer.valueOf(5).equals(Config.resolveFloatingFeature("getInt", Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY, 20271, true, false, false, false, false, "com.samsung.android.app.notes"))
        && Config.resolveFloatingFeature("getInt", Config.FF_SAMSUNG_SEARCH_SEMANTIC_VERSION, 20271, true, false, false, false, true, "com.sec.android.gallery3d") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_MSCH_NLSEARCH, 20271, true, false, false, false, true, "com.sec.android.gallery3d") == null);
    java.nio.file.Path postFsPath = java.nio.file.Paths.get("app/src/full/assets/ai-ff-fix/post-fs-data.sh");
    byte[] postFsBytes = java.nio.file.Files.readAllBytes(postFsPath);
    String postFsText = new String(postFsBytes, java.nio.charset.StandardCharsets.UTF_8);
    boolean postFsParity = !postFsText.contains("\r");
    java.util.Set<String> postFsScalarTags = new java.util.LinkedHashSet<>();
    java.util.regex.Matcher scalarMatcher = java.util.regex.Pattern.compile(
        "printf '\\s*<(SEC_FLOATING_FEATURE_[A-Z0-9_]+)>([^<]*)</\\1>").matcher(postFsText);
    java.util.Map<String, Integer> scalarCounts = new java.util.LinkedHashMap<>();
    while (scalarMatcher.find()) {
      String k = scalarMatcher.group(1);
      if ("SEC_FLOATING_FEATURE_GALLERY_CONFIG_ZOOM_TYPE".equals(k)
          || "SEC_FLOATING_FEATURE_COMMON_CONFIG_SEP_CATEGORY".equals(k)
          || "SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE".equals(k)
          || "SEC_FLOATING_FEATURE_SYSTEMUI_CONFIG_EDGELIGHTING_FRAME_EFFECT".equals(k)
          || "SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE".equals(k)
          || "SEC_FLOATING_FEATURE_SAIV_CONFIG_MIDAS".equals(k)
          || "SEC_FLOATING_FEATURE_GALLERY_CONFIG_LIVEFOCUS_EFFECT_DUAL_BOKEH".equals(k)) {
        continue;
      }
      postFsScalarTags.add(k);
      scalarCounts.put(k, scalarCounts.getOrDefault(k, 0) + 1);
    }
    for (java.util.Map.Entry<String, String> tag : FloatingFeaturePatchHelper.SAFE_AI_TAGS.entrySet()) {
      String xmlLine = "<" + tag.getKey() + ">" + tag.getValue() + "</" + tag.getKey() + ">";
      int first = postFsText.indexOf(xmlLine);
      int second = first >= 0 ? postFsText.indexOf(xmlLine, first + xmlLine.length()) : -1;
      if (first < 0 || second < 0 || !Integer.valueOf(2).equals(scalarCounts.get(tag.getKey()))) {
        postFsParity = false;
      }
    }
    if (!postFsScalarTags.equals(FloatingFeaturePatchHelper.SAFE_AI_TAGS.keySet())) {
      postFsParity = false;
    }
    check("v4.6 pdi: post-fs-data.sh stays LF-only and mirrors all 61 SAFE_AI_TAGS 1:1 (replace + insert)", postFsParity);
    RestartHelper.PrefsSnapshot snapNowOff = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase, false, false, false, false);
    RestartHelper.PrefsSnapshot snapNowOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, true, false, "SM-S958B", "Galaxy S27 Ultra", "", "", false, pBase, false, false, false, true);
    RestartHelper.RestartPlan planNowPdi = RestartHelper.computePlan(snapNowOff, snapNowOn);
    check("v4.0 pdi: RestartHelper stops SmartSuggestions, PAC, My Collection, Dressroom, and Rubin when Now Suite changes",
        planNowPdi.packagesToForceStop.contains("com.samsung.android.smartsuggestions")
        && planNowPdi.packagesToForceStop.contains("com.samsung.android.pac")
        && planNowPdi.packagesToForceStop.contains("com.samsung.android.app.memory")
        && planNowPdi.packagesToForceStop.contains("com.samsung.android.app.dressroom")
        && planNowPdi.packagesToForceStop.contains("com.samsung.android.rubin.app"));
    CompatChecker.DeviceSnapshot pacOnlySnap = new CompatChecker.DeviceSnapshot(
        36, 90000, 20261, null, null, null, false, null,
        true, false, false, true, true,
        null, null, null, null, null,
        null, null, null, null, null, null,
        null, 36, "16", true, false, false, "sep_basic", false, "1.0.00.75");
    CompatChecker.DeviceSnapshot memOnlySnap = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, null, null, "1.0.00.60", false, null,
        true, false, false, true, true,
        null, null, null, null, null,
        null, null, null, null, null, null,
        null, 37, "17", true, false, false, "sep_basic", false, null);
    check("v4.0 pdi: CompatChecker unlocks CAT_NOW_SUITE and auto-setup when only PAC or My Collection is installed",
        CompatChecker.evaluate(pacOnlySnap).get(CompatChecker.CAT_NOW_SUITE).available
        && CompatChecker.evaluate(memOnlySnap).get(CompatChecker.CAT_NOW_SUITE).available
        && Boolean.TRUE.equals(CompatChecker.computeAutoSetupPrefs(pacOnlySnap).get(Config.K_NOW_SUITE))
        && Boolean.TRUE.equals(CompatChecker.computeAutoSetupPrefs(memOnlySnap).get(Config.K_NOW_SUITE)));
    String pdiRec = null, pacRec = null, memRec = null;
    boolean pacCompat36 = false, memCompat36 = true, memCompat37 = false;
    for (CompatChecker.CompanionRequirement cr : compS26) {
      if ("com.samsung.android.smartsuggestions".equals(cr.packageName)) pdiRec = cr.recommendedVersion;
      if ("com.samsung.android.pac".equals(cr.packageName)) pacRec = cr.recommendedVersion;
      if ("com.samsung.android.app.memory".equals(cr.packageName)) { memRec = cr.recommendedVersion; memCompat37 = cr.compatibleWithDevice; }
    }
    for (CompatChecker.CompanionRequirement cr : comp90) {
      if ("com.samsung.android.pac".equals(cr.packageName)) pacCompat36 = cr.compatibleWithDevice;
      if ("com.samsung.android.app.memory".equals(cr.packageName)) memCompat36 = cr.compatibleWithDevice;
    }
    check("v4.0 pdi: companionRequirements tracks SmartSuggestions 7.4.02.9+, PAC 1.0.00.75+ (minSdk 36), and My Collection 1.0.00.60+ (minSdk 37)",
        "7.4.02.9+".equals(pdiRec) && "1.0.00.75+".equals(pacRec) && "1.0.00.60+".equals(memRec)
        && pacCompat36 && !memCompat36 && memCompat37);
    java.util.List<CompatChecker.ScopeEntry> nowScopeList = CompatChecker.buildScopeChecklist(
        new java.util.HashSet<>(java.util.Arrays.asList("com.samsung.android.smartsuggestions", "com.samsung.android.pac", "com.samsung.android.app.memory")),
        new java.util.HashSet<>(java.util.Collections.singletonList("now_suite")),
        false, false, false, true, false, false);
    boolean hasPdiScope = false, hasPacScope = false, hasMemScope = false;
    for (CompatChecker.ScopeEntry se : nowScopeList) {
      if ("com.samsung.android.smartsuggestions".equals(se.packageName)) hasPdiScope = true;
      if ("com.samsung.android.pac".equals(se.packageName)) hasPacScope = true;
      if ("com.samsung.android.app.memory".equals(se.packageName)) hasMemScope = true;
    }
    check("v4.0 pdi: buildScopeChecklist includes PDI, PAC, and My Collection when Now Suite is active",
        hasPdiScope && hasPacScope && hasMemScope);

    // 18. v4.2.0 One UI 9.5 redesign: HomeUiState, PendingRestartStore, WCAG contrast,
    //     AskBixbyDiagnostics, LogEntryParser, Collections AI bridge, and AiEdgeGlowOverlay timings
    HomeUiState.Snapshot hIncFs = HomeUiState.resolve(false, true, true, true, false, 2, false);
    HomeUiState.Snapshot hInactive = HomeUiState.resolve(false, true, false, true, false, 2, false);
    HomeUiState.Snapshot hSetup = HomeUiState.resolve(true, true, false, true, false, 2, false);
    HomeUiState.Snapshot hPaused = HomeUiState.resolve(true, true, false, false, true, 2, false);
    HomeUiState.Snapshot hPending = HomeUiState.resolve(true, true, false, true, true, 1, true);
    HomeUiState.Snapshot hHealthy = HomeUiState.resolve(true, true, false, true, true, 0, false);
    check("v4.2 home: HomeUiState enforces strict 5-tier priority (blocked > setup > paused > pending > healthy)",
        hIncFs.mode == HomeUiState.Mode.BLOCKED_INCFS
        && hInactive.mode == HomeUiState.Mode.BLOCKED_INACTIVE
        && hSetup.mode == HomeUiState.Mode.SETUP_REQUIRED
        && hPaused.mode == HomeUiState.Mode.PAUSED_BY_USER
        && hPending.mode == HomeUiState.Mode.CHANGES_PENDING
        && hHealthy.mode == HomeUiState.Mode.HEALTHY
        && "Samsung Capture".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.smartcapture"))
        && "Bixby".equals(HomeUiState.friendlyPackageName("com.samsung.android.bixby.agent"))
        && HomeUiState.formatPendingBarLabel(1, true).contains("System UI")
        && HomeUiState.formatPendingCardSummary(3, false).contains("3 apps"));

    String snapJson42 = PendingRestartStore.serializeSnapshot(snapNowOff);
    RestartHelper.PrefsSnapshot roundTripSnap = PendingRestartStore.deserializeSnapshot(snapJson42);
    check("v4.2 restart: PendingRestartStore serializes and deserializes PrefsSnapshot cleanly",
        roundTripSnap != null
        && roundTripSnap.enabled == snapNowOff.enabled
        && roundTripSnap.oneui == snapNowOff.oneui
        && roundTripSnap.aiVersion == snapNowOff.aiVersion
        && roundTripSnap.nowSuite == snapNowOff.nowSuite);

    PendingRestartStore.State st42 = new PendingRestartStore.State(snapNowOff, java.util.Collections.emptyList(), false);
    RestartHelper.RestartPlan pending42 = PendingRestartStore.computePending(st42, snapNowOn);
    check("v4.2 restart: computePending detects Now Suite diff targets",
        pending42.hasActions() && pending42.packagesToForceStop.contains("com.samsung.android.smartsuggestions"));

    // No-root failure must keep all targets pending (never clear baseline when root fails or is denied)
    RestartHelper.ExecResult noRootRes = new RestartHelper.ExecResult(
        false, 0, false, "no root",
        java.util.Collections.emptyList(), pending42.packagesToForceStop, false, false);
    PendingRestartStore.State afterNoRoot = PendingRestartStore.afterExecution(st42, snapNowOn, pending42, noRootRes, true);
    check("v4.2 restart: failed/no-root restart preserves baseline and pending targets",
        !noRootRes.allSucceeded()
        && PendingRestartStore.computePending(afterNoRoot, snapNowOn).packagesToForceStop.size() == pending42.packagesToForceStop.size());

    // Partial failure retains only failed package + failed System UI for retry
    RestartHelper.RestartPlan partialAttempt = new RestartHelper.RestartPlan(pending42.packagesToForceStop, true);
    RestartHelper.ExecResult partialRes = new RestartHelper.ExecResult(
        true, 1, false, "partial failure",
        java.util.Collections.singletonList("com.samsung.android.smartsuggestions"),
        java.util.Collections.singletonList("com.samsung.android.app.memory"),
        true, false);
    PendingRestartStore.State afterPartial = PendingRestartStore.afterExecution(st42, snapNowOn, partialAttempt, partialRes, true);
    RestartHelper.RestartPlan retryPlan = PendingRestartStore.computePending(afterPartial, snapNowOn);
    check("v4.2 restart: partial failure retains only failed packages and failed System UI for retry",
        !partialRes.allSucceeded()
        && retryPlan.packagesToForceStop.equals(java.util.Collections.singletonList("com.samsung.android.app.memory"))
        && retryPlan.needsSystemUiRestart);

    check("OneSU Samsung shares the KernelSU package but keeps its own label",
        "OneSU".equals(RootManager.displayName("me.weishu.kernelsu", "OneSU"))
        && "KernelSU".equals(RootManager.displayName("me.weishu.kernelsu", "KernelSU"))
        && "KernelSU".equals(RootManager.displayName("me.weishu.kernelsu", null))
        && "KernelSU Next".equals(RootManager.displayName("com.rifsxd.ksunext", "OneSU")));
    check("Permanent unlocks keep shell settings separate from device properties",
        java.util.Arrays.stream(PermanentOption.values()).filter(o -> !o.needsRoot()).count() == 8
        && PermanentOption.setting("SPLIT") == PermanentOption.SPLIT
        && PermanentOption.setting("BIXBY") == null && PermanentOption.setting("WFD") == null
        && PermanentOption.setting("HEADLINE") == null && PermanentOption.setting("any.key") == null
        && PermanentOption.setting(null) == null && !PermanentOption.SPLIT.accepts("true")
        && !PermanentOption.SPLIT.accepts("") && !PermanentOption.HEADLINE.accepts("true; exit"));
    check("Bixby effects invert the block flag and keep default distinct from disabled",
        PermanentOption.BIXBY.key.equals("persist.debug.block_headlin_bixby_automation_effect")
        && "false".equals(PermanentOption.BIXBY.encode(true))
        && PermanentOption.BIXBY.enabled("false") && !PermanentOption.BIXBY.enabled("true")
        && !PermanentOption.BIXBY.enabled("") && "true".equals(PermanentOption.HEADLINE.encode(true))
        && "1".equals(PermanentOption.WFD.encode(true)));
    class FakeOption implements PermanentOption.Access, PermanentOption.Backup {
        String value = "0", original;
        boolean refuseBackup, ignoreWrite;
        int writes;
        public String read() { return value; }
        public boolean write(String next) { writes++; if (!ignoreWrite) value = next; return true; }
        public String original() { return original; }
        public boolean save(String v) { if (refuseBackup) return false; original = v; return true; }
    }
    FakeOption testOption = new FakeOption();
    check("Stale and absent settings cannot be overwritten",
        PermanentOption.SPLIT.apply(testOption, testOption, "1", "0") == PermanentOption.Result.STALE
        && PermanentOption.SPLIT.apply(testOption, testOption, null, "1") == PermanentOption.Result.STALE
        && testOption.writes == 0);
    testOption.refuseBackup = true;
    check("Backup failure prevents writes",
        PermanentOption.SPLIT.apply(testOption, testOption, "0", "1") == PermanentOption.Result.BACKUP_FAILED
        && testOption.writes == 0);
    testOption.refuseBackup = false;
    testOption.ignoreWrite = true;
    check("Ignoring a setting is detected even when the command succeeds",
        PermanentOption.SPLIT.apply(testOption, testOption, "0", "1") == PermanentOption.Result.UNVERIFIED
        && "0".equals(testOption.original));
    testOption.ignoreWrite = false;
    check("Original value survives retry and is cleared after a verified restore",
        PermanentOption.SPLIT.apply(testOption, testOption, "0", "1") == PermanentOption.Result.VERIFIED
        && "0".equals(testOption.original) && "1".equals(testOption.value)
        && PermanentOption.SPLIT.apply(testOption, testOption, "1", testOption.original) == PermanentOption.Result.VERIFIED
        && "0".equals(testOption.value) && testOption.original == null);
    testOption.value = "";
    check("Unset properties restore to the empty default",
        PermanentOption.BIXBY.apply(testOption, testOption, "", "false") == PermanentOption.Result.VERIFIED
        && "".equals(testOption.original)
        && PermanentOption.BIXBY.apply(testOption, testOption, "false", "") == PermanentOption.Result.VERIFIED
        && "".equals(testOption.value) && testOption.original == null);
    List<String> requested = new java.util.ArrayList<>();
    RestartHelper.RestartPlan mixed = RestartHelper.planForPackages(java.util.Arrays.asList(
        "com.example.one", "com.example.two", "com.example.one", "com.android.systemui",
        Config.PKG, "com.android.settings", "me.weishu.kernelsu", "moe.shizuku.privileged.api",
        "com.topjohnwu.magisk", "com.rifsxd.ksunext", "com.bad;id"), true);
    RestartHelper.ExecResult stopped = RestartHelper.stopAppsOnly(mixed, pkg -> {
        requested.add(pkg);
        return requested.size() == 1;
    });
    check("Shizuku only receives filtered, unique app targets and never System UI",
        requested.equals(java.util.Arrays.asList("com.example.one", "com.example.two"))
        && !stopped.systemUiAttempted && !stopped.systemUiSucceeded && !stopped.allSucceeded());
    PendingRestartStore.State afterStop = PendingRestartStore.afterExecution(
        st42, snapNowOn, mixed, stopped, true);
    RestartHelper.RestartPlan remaining = PendingRestartStore.computePending(afterStop, snapNowOn);
    check("Shizuku disconnect retains only failed apps and deferred System UI",
        remaining.needsSystemUiRestart
        && remaining.packagesToForceStop.equals(java.util.Collections.singletonList("com.example.two")));
    RestartHelper.ExecResult denied = new RestartHelper.ExecResult(false, 0, false, "Access denied");
    check("Denied Shizuku access preserves pending state",
        PendingRestartStore.afterExecution(afterStop, snapNowOn, remaining, denied, true) == afterStop);
    RestartHelper.ExecResult appRetry = RestartHelper.stopAppsOnly(remaining, pkg -> true);
    PendingRestartStore.State afterRetry = PendingRestartStore.afterExecution(
        afterStop, snapNowOn, remaining, appRetry, true);
    RestartHelper.RestartPlan deferred = PendingRestartStore.computePending(afterRetry, snapNowOn);
    check("Shizuku app retry leaves the separate System UI reminder",
        appRetry.allSucceeded() && !appRetry.systemUiAttempted && deferred.needsSystemUiRestart
        && deferred.packagesToForceStop.isEmpty());

    // Full success advances baseline and clears all pending items
    RestartHelper.ExecResult fullOkRes = new RestartHelper.ExecResult(
        true, 1, true, "All changes applied.",
        java.util.Collections.singletonList("com.samsung.android.app.memory"),
        java.util.Collections.emptyList(),
        true, true);
    PendingRestartStore.State afterFullOk = PendingRestartStore.afterExecution(afterPartial, snapNowOn, retryPlan, fullOkRes, true);
    check("v4.2 restart: full success clears pending targets and reports allSucceeded()",
        fullOkRes.allSucceeded()
        && !PendingRestartStore.computePending(afterFullOk, snapNowOn).hasActions());

    // WCAG contrast math & friendly device name
    double bwContrast = SeslDesignHelper.contrastRatio(0xFF000000, 0xFFFFFFFF);
    int onLightAccent = SeslDesignHelper.accessibleOnColor(0xFFE0ECFF, 0xFFFFFFFF);
    int onDarkAccent = SeslDesignHelper.accessibleOnColor(0xFF1452CC, 0xFFFFFFFF);
    int onMidAccent = SeslDesignHelper.accessibleOnColor(0xFF387AFF, 0xFFFFFFFF);
    int readableOnWhite = SeslDesignHelper.ensureReadableTextColor(0xFF9EC5FF, 0xFFFFFFFF, 0xFF1C1C1E);
    check("v4.2 contrast: WCAG contrastRatio, accessibleOnColor, ensureReadableTextColor >= 4.5:1, and friendlyDeviceName",
        bwContrast > 20.9
        && SeslDesignHelper.contrastRatio(onLightAccent, 0xFFE0ECFF) >= 4.5
        && SeslDesignHelper.contrastRatio(onDarkAccent, 0xFF1452CC) >= 4.5
        && SeslDesignHelper.contrastRatio(onMidAccent, 0xFF387AFF) >= 4.5
        && SeslDesignHelper.contrastRatio(readableOnWhite, 0xFFFFFFFF) >= 4.5
        && "Galaxy S26 Ultra".equals(SeslDesignHelper.friendlyDeviceName("", "SM-S948B"))
        && "Galaxy S25 Ultra".equals(SeslDesignHelper.friendlyDeviceName(null, "SM-S938U")));

    // Ask Bixby 6-state diagnostics: Gate 3 MUST be UNKNOWN (not PASSED) until verified via opt-in probe
    AskBixbyDiagnostics.Report bixUnverified = AskBixbyDiagnostics.evaluate(
        37, 20271, true, "Patched", "6.3.50", "5.0.20.6",
        "system/priv-app", true, true, true, true, "sep_basic", null);
    AskBixbyDiagnostics.Report bixVerified = AskBixbyDiagnostics.evaluate(
        37, 20271, true, "Patched", "6.3.50", "5.0.20.6",
        "system/priv-app", true, true, true, true, "sep_basic", Boolean.TRUE);
    AskBixbyDiagnostics.Report bixSepLite = AskBixbyDiagnostics.evaluate(
        37, 20263, false, "Stock", "6.3.50", "5.0.20.6",
        "user /data/app (missing priv-app permissions)", false, true, true, false, "sep_lite_new", Boolean.FALSE);
    AskBixbyDiagnostics.Report bixMissing = AskBixbyDiagnostics.evaluate(
        37, 20271, true, "Patched", "6.3.50", null,
        "missing", false, false, false, false, "sep_basic", null);
    check("v4.2 diagnostics: AskBixbyDiagnostics marks unverified Gate 3 as UNKNOWN, verified as PASSED, sep_lite as WARNING, missing app as FAILED",
        bixUnverified.passedCount == 2 && bixUnverified.gates.size() == 3
        && bixUnverified.gates.get(0).state == DiagState.PASSED
        && bixUnverified.gates.get(1).state == DiagState.PASSED
        && bixUnverified.gates.get(2).state == DiagState.UNKNOWN
        && bixVerified.passedCount == 3 && bixVerified.gates.get(2).state == DiagState.PASSED
        && bixSepLite.gates.get(0).state == DiagState.WARNING
        && bixSepLite.gates.get(1).state == DiagState.WARNING
        && bixSepLite.gates.get(2).state == DiagState.WARNING
        && bixMissing.gates.get(1).state == DiagState.FAILED
        && Boolean.TRUE.equals(AskBixbyDiagnostics.parseOnboardingFromProbe("bixby_provision_completed=1"))
        && Boolean.FALSE.equals(AskBixbyDiagnostics.parseOnboardingFromProbe("bixby_provision_completed=0"))
        && AskBixbyDiagnostics.parseOnboardingFromProbe("bixby_provision_completed=null") == null);

    String liveBixby = "[Ask Bixby Live Root Probes (su)]\nLive bixby_provision_completed (su): ";
    String staleBixby = "\n\n[Opt-in Root Crash & Hook Logs (Sanitized)]\nbixby_provision_completed=true";
    check("Bixby retains only the current provider result, ignoring historical log lines",
        Boolean.FALSE.equals(AskBixbyDiagnostics.parseOnboardingFromProbe(
            liveBixby + "Row: 0 bixby_provision_completed=0" + staleBixby))
        && Boolean.TRUE.equals(AskBixbyDiagnostics.parseOnboardingFromProbe(
            liveBixby + "Row: 0 bixby_provision_completed = true" + staleBixby))
        && AskBixbyDiagnostics.parseOnboardingFromProbe(liveBixby + "(timed out)" + staleBixby) == null
        && AskBixbyDiagnostics.parseOnboardingFromProbe("bixby_provision_completed=10") == null
        && AskBixbyDiagnostics.parseOnboardingFromProbe(liveBixby +
            "bixby_provision_completed=1 | bixby_provision_completed=0") == null);
    check("Bixby reopens with either verified outcome on the same installation",
        Boolean.TRUE.equals(AskBixbyDiagnostics.lastObservation("a","a",100,101,true))
        && Boolean.FALSE.equals(AskBixbyDiagnostics.lastObservation("a","a",100,101,false)));
    check("Bixby rejects missing, changed, expired, future and failed observations",
        AskBixbyDiagnostics.lastObservation(null,"a",100,101,true) == null
        && AskBixbyDiagnostics.lastObservation("b","a",100,101,true) == null
        && AskBixbyDiagnostics.lastObservation("a","a",100,100+86400000L,true) == null
        && AskBixbyDiagnostics.lastObservation("a","a",102,101,true) == null
        && AskBixbyDiagnostics.lastObservation("a","a",100,101,null) == null);
    check("Verifying a manual provider does not claim Samsung integration",
        CollectionsKeyStore.manualSummary("Gemini",true).contains("Gemini test passed")
        && CollectionsKeyStore.manualSummary("Gemini",true).contains("separate")
        && CollectionsKeyStore.manualSummary("Gemini",false).contains("Manual AI tools"));
    check("Shorts troubleshooting distinguishes the creation flow from the menu",
        AppReadiness.shortsHelp().contains("five different local photos")
        && AppReadiness.shortsHelp().contains("Studio"));

    // Structured log parser
    LogEntryParser.Entry logE1 = LogEntryParser.parseLine(
        "12-13 07:31:42.105  2410  2410 I OneUI10Spoof: hooked AI_VERSION=20271");
    LogEntryParser.Entry logE2 = LogEntryParser.parseLine(
        "E/OneUI10SysUiReplies(2410): inline bridge failed");
    check("v4.2 logs: LogEntryParser parses threadtime and brief lines with friendly sources and error flags",
        logE1 != null && "07:31:42".equals(logE1.timestamp) && "Module hooks".equals(logE1.source) && !logE1.isError()
        && logE2 != null && "Smart Replies".equals(logE2.source) && logE2.isError());

    // My Collections AI Bridge: key masking, config fingerprint invalidation, HTTPS check, HTTP classification, conflict resolver
    String fp1 = CollectionsKeyStore.computeConfigFingerprint("gemini", "gemini-2.5-flash", "", "9a4f", 1);
    String fp2 = CollectionsKeyStore.computeConfigFingerprint("gemini", "gemini-2.5-pro", "", "9a4f", 1);
    String fp3 = CollectionsKeyStore.computeConfigFingerprint("gemini", "gemini-2.5-flash", "", "9a4f", 2);
    check("v4.2 collections: key mask, fingerprint invalidation, HTTPS validation, probe URLs, HTTP status & conflict states",
        "Saved \u00b7 ending 9a4f".equals(CollectionsKeyStore.maskKeyLast4("sk-test-key-9a4f"))
        && "Not added".equals(CollectionsKeyStore.maskKeyLast4(""))
        && !fp1.equals(fp2) && !fp1.equals(fp3)
        && CollectionsKeyStore.isValidHttpsEndpoint("https://api.example.com/v1")
        && !CollectionsKeyStore.isValidHttpsEndpoint("http://api.example.com/v1")
        && !CollectionsKeyStore.isValidHttpsEndpoint("https://bad host/v1")
        && "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash".equals(
            CollectionsAiClient.buildProbeUrl("gemini", "gemini-2.5-flash", ""))
        && "https://api.example.com/v1/models".equals(
            CollectionsAiClient.buildProbeUrl("custom", "my-model", "https://api.example.com/v1/chat/completions"))
        && CollectionsAiClient.classifyHttpStatus(200, "{}") == CollectionsAiClient.TestState.VERIFIED
        && CollectionsAiClient.classifyHttpStatus(401, "unauthorized") == CollectionsAiClient.TestState.REJECTED
        && CollectionsAiClient.classifyHttpStatus(403, "quota exceeded") == CollectionsAiClient.TestState.QUOTA_REACHED
        && CollectionsAiClient.classifyHttpStatus(403, "forbidden") == CollectionsAiClient.TestState.REJECTED
        && CollectionsAiClient.classifyHttpStatus(404, "not found") == CollectionsAiClient.TestState.MODEL_UNAVAILABLE
        && CollectionsAiClient.classifyHttpStatus(429, "rate limit") == CollectionsAiClient.TestState.QUOTA_REACHED
        && CollectionsAiClient.classifyHttpStatus(503, "down") == CollectionsAiClient.TestState.NETWORK_UNAVAILABLE
        && CollectionsAiClient.resolveConflictState(false, null) == CollectionsAiClient.ConflictState.NONE
        && CollectionsAiClient.resolveConflictState(true, Boolean.FALSE) == CollectionsAiClient.ConflictState.INSTALLED_ONLY
        && CollectionsAiClient.resolveConflictState(true, Boolean.TRUE) == CollectionsAiClient.ConflictState.CONFIRMED_ACTIVE
        && CollectionsAiClient.resolveConflictState(true, null) == CollectionsAiClient.ConflictState.UNABLE_TO_VERIFY);

    // AiEdgeGlowOverlay refined durations (Section 12)
    check("v4.7.1 motion: sparkle pulses last 50 percent longer",
        AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.OPEN) == 1500L
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.SETUP) == 1350L
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.SAVE) == 1350L
        && AiEdgeGlowOverlay.durationMs(AiEdgeGlowOverlay.PulseKind.APPLY) == 1950L);

    // 19. v4.3.0: Gallery Remaster/Live Effect/Zoom Enhancer, Edge Panel, Smart View, Weather AI, ChatGPT Fallback
    check("v4.3 csv & edge helpers: mergeCsvTokens, mergeEdgePanelConfig, needsEdgePanelBoost",
        "VIDEO,FLIPSUIT_LOCK,GENWEATHER".equals(
            Config.mergeCsvTokens("VIDEO,FLIPSUIT_LOCK", Config.WEATHER_WALLPAPER_TOKENS))
        && "landscape,panel,avoidNotch".equals(
            Config.mergeEdgePanelConfig("landscape,-edge_panel,off,panel,avoidNotch"))
        && "panel".equals(Config.mergeEdgePanelConfig("off,-edge_panel"))
        && Config.needsEdgePanelBoost("")
        && Config.needsEdgePanelBoost("off,-edge_panel")
        && Config.needsEdgePanelBoost("landscape,-edge_panel")
        && !Config.needsEdgePanelBoost("panel")
        && !Config.needsEdgePanelBoost("landscape,panel,WINNER")
        && Config.isGalleryZoomEnhancerFeatureName("SUPPORT_REMASTER_ZOOM_ENHANCER")
        && Config.isGalleryZoomEnhancerFeatureName("SUPPORT_ZOOM_ENHANCER_TIMESTAMP")
        && !Config.isGalleryZoomEnhancerFeatureName("SUPPORT_OBJECT_ERASER"));

    check("v4.3 gallery/remaster/liveeffect/zoom: resolves AI-safe targets and merges CSV cleanly",
        Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_SAIV_SUPPORT_AI_REVITAL, 20271, true, true, false, false, false,
            "com.samsung.android.photoremasterservice", null, false, false, false))
        && "1.9,4".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_SAIV_CONFIG_AI_REVITAL_VERSION, 20271, true, true, false, false, false,
            "com.sec.android.gallery3d", null, false, false, false))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_MMFW_SUPPORT_AI_UPSCALER, 20271, true, true, false, false, false,
            "com.samsung.android.liveeffectservice", null, false, false, false))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_VIEW, 20271, true, true, false, false, false,
            "com.samsung.android.liveeffectservice", null, false, false, false))
        && "ZOOM_2K".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_GALLERY_ZOOM_TYPE, 20271, true, true, false, false, false,
            "com.sec.android.gallery3d", "", false, false, false))
        && Config.resolveFloatingFeature(
            "getString", Config.FF_GALLERY_ZOOM_TYPE, 20271, true, true, false, false, false,
            "com.sec.android.gallery3d", "ZOOM_4K", false, false, false) == null
        && String.valueOf(Config.resolveFloatingFeature(
            "getString", Config.FF_SAIV_CONFIG_MIDAS, 20271, true, true, false, false, false,
            "com.sec.android.gallery3d", "CUSTOM_TOKEN,UPSCALE", false, false, false)).startsWith("CUSTOM_TOKEN,UPSCALE,")
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_GS, 20271, true, true, false, false, false,
            "com.samsung.android.liveeffectservice", null, false, false, false))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_GS, 20271, true, false, false, false, false,
            "com.samsung.android.liveeffectservice", null, true, false, false))
        && Config.DEFAULT_ZOOM_ENHANCER_RANGE.equals(Config.resolveFloatingFeature(
            "getString", Config.FF_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE, 20271, true, false, false, false, false,
            "com.sec.android.gallery3d", null, false, true, false)));

    check("v4.3 weather ai & smart view: non-destructive CSV/ Continuity/ AllShare/ WFD resolvers",
        "VIDEO,FLIPSUIT,GENWEATHER".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_LOCKSCREEN_WALLPAPER_STYLE, 20271, true, false, false, false, true,
            "com.samsung.android.wallpaper.live", "VIDEO,FLIPSUIT", false, false, false))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
            "getBoolean", Config.FF_SMART_VIEW_APP_CAST, 20271, true, false, false, false, false,
            "com.samsung.android.smartmirroring", null, false, false, true))
        && Integer.valueOf(15).equals(Config.resolveFloatingFeature(
            "getInt", Config.FF_MCF_SUPPORT_CONTINUITY, 20271, true, false, false, false, false,
            "com.samsung.android.smartmirroring", Integer.valueOf(10), false, false, true))
        && Integer.valueOf(22).equals(Config.resolveFloatingFeature(
            "getInt", Config.FF_MCF_SUPPORT_CONTINUITY, 20271, true, false, false, false, false,
            "com.samsung.android.smartmirroring", Integer.valueOf(22), false, false, true))
        && "DMC_ONLY".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_ALLSHARE_CONFIG_VERSION, 20271, true, false, false, false, false,
            "com.samsung.android.smartmirroring", "", false, false, true))
        && Config.resolveFloatingFeature(
            "getString", Config.FF_ALLSHARE_CONFIG_VERSION, 20271, true, false, false, false, false,
            "com.samsung.android.smartmirroring", "ALL", false, false, true) == null
        && Boolean.TRUE.equals(Config.resolveSmartViewProp("getBoolean", Config.PROP_WFD_ENABLE, true))
        && "1".equals(Config.resolveSmartViewProp("get", Config.PROP_WFD_ENABLE, true))
        && Config.resolveSmartViewProp("get", Config.PROP_WFD_ENABLE, false) == null
        && Config.shouldSkipVersionSpoof("com.samsung.android.liveeffectservice")
        && Config.shouldSkipVersionSpoof("com.samsung.android.wallpaper.live")
        && Config.shouldSkipVersionSpoof("com.samsung.android.smartmirroring")
        && SpoofHooks.activeAiSuites("com.samsung.android.smartmirroring", true, false, false, false, false, true).contains("smart_view"));

    String edgeStockXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
        + "<SecFloatingFeatureSet>\n"
        + "    <SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE>landscape,-edge_panel</SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE>\n"
        + "    <SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE>VIDEO,FLIPSUIT</SEC_FLOATING_FEATURE_LOCKSCREEN_CONFIG_WALLPAPER_STYLE>\n"
        + "    <SEC_FLOATING_FEATURE_GALLERY_CONFIG_ZOOM_TYPE>ZOOM_4K</SEC_FLOATING_FEATURE_GALLERY_CONFIG_ZOOM_TYPE>\n"
        + "</SecFloatingFeatureSet>\n";
    String patchedNoEdge = FloatingFeaturePatchHelper.patchFloatingFeatureXml(edgeStockXml, false, false);
    String patchedWithEdge = FloatingFeaturePatchHelper.patchFloatingFeatureXml(edgeStockXml, false, true);
    check("v4.3 ffpatch: CSV-merges wallpaper/midas/bokeh, keeps ZOOM_4K, merges Edge panel only when requested",
        patchedNoEdge != null && patchedWithEdge != null
        && "landscape,-edge_panel".equals(FloatingFeaturePatchHelper.readTagValue(patchedNoEdge, Config.FF_COMMON_CONFIG_EDGE))
        && !FloatingFeaturePatchHelper.hasEdgePanelEnabled(patchedNoEdge)
        && "landscape,panel".equals(FloatingFeaturePatchHelper.readTagValue(patchedWithEdge, Config.FF_COMMON_CONFIG_EDGE))
        && FloatingFeaturePatchHelper.hasEdgePanelEnabled(patchedWithEdge)
        && "frame_effect".equals(FloatingFeaturePatchHelper.readTagValue(patchedWithEdge, Config.FF_SYSUI_EDGELIGHTING_FRAME_EFFECT))
        && "VIDEO,FLIPSUIT,GENWEATHER".equals(FloatingFeaturePatchHelper.readTagValue(patchedWithEdge, Config.FF_LOCKSCREEN_WALLPAPER_STYLE))
        && "ZOOM_4K".equals(FloatingFeaturePatchHelper.readTagValue(patchedWithEdge, Config.FF_GALLERY_ZOOM_TYPE))
        && postFsText.contains("INCLUDE_EDGE_PANEL=0")
        && postFsText.contains("SEC_FLOATING_FEATURE_SAIV_SUPPORT_3DPHOTO_VIEW")
        && postFsText.contains("SEC_FLOATING_FEATURE_COMMON_CONFIG_EDGE"));

    CompatChecker.DeviceSnapshot noWifiSvSnap = new CompatChecker.DeviceSnapshot(
        35, 70000, 20250, null, null, null, false, null,
        true, false, false, true, true,
        null, null, null, null, null, null, null, null, null, null, null,
        null, 35, "15", true, false, false, "sep_basic", false, null,
        "1.0", "1.0", "8.0", false, "off,-edge_panel");
    CompatChecker.DeviceSnapshot readySvSnap = new CompatChecker.DeviceSnapshot(
        35, 70000, 20250, null, null, null, false, null,
        true, false, false, true, true,
        null, null, null, null, null, null, null, null, null, null, null,
        null, 35, "15", true, false, false, "sep_basic", false, null,
        "1.0", "1.0", "8.0", true, "landscape,-edge_panel");
    check("v4.3 compat: Smart View honors Wi-Fi Direct capability & Edge Panel detects disabled ROM XML",
        !CompatChecker.evaluate(noWifiSvSnap).get(CompatChecker.CAT_SMART_VIEW).available
        && CompatChecker.evaluate(readySvSnap).get(CompatChecker.CAT_SMART_VIEW).available
        && CompatChecker.evaluate(readySvSnap).get(CompatChecker.CAT_EDGE_PANEL).available
        && Boolean.TRUE.equals(CompatChecker.computeAutoSetupPrefs(readySvSnap).get(Config.K_SMART_VIEW))
        && !CompatChecker.computeAutoSetupPrefs(readySvSnap).containsKey(Config.K_FF_EDGE_PANEL_BOOST));

    RestartHelper.PrefsSnapshot v43Base = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot v43On = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, true, true, true);
    RestartHelper.RestartPlan v43Plan = RestartHelper.computePlan(v43Base, v43On);
    String v43Json = PendingRestartStore.serializeSnapshot(v43On);
    RestartHelper.PrefsSnapshot v43Deser = PendingRestartStore.deserializeSnapshot(v43Json);
    check("v4.3 restart & pending store: tracks liveEffectGs, zoomEnhancer, and smartView cleanly",
        v43Plan.packagesToForceStop.contains("com.samsung.android.liveeffectservice")
        && v43Plan.packagesToForceStop.contains("com.sec.android.gallery3d")
        && v43Plan.packagesToForceStop.contains("com.samsung.android.photoremasterservice")
        && v43Plan.packagesToForceStop.contains("com.samsung.android.smartmirroring")
        && v43Deser != null && v43Deser.liveEffectGs && v43Deser.zoomEnhancer && v43Deser.smartView);

    java.util.Map<String, Object> bk43In = new java.util.LinkedHashMap<>();
    bk43In.put(Config.K_LIVE_EFFECT_GS, Boolean.TRUE);
    bk43In.put(Config.K_GALLERY_ZOOM_ENHANCER, Boolean.TRUE);
    bk43In.put(Config.K_SMART_VIEW, Boolean.TRUE);
    bk43In.put(Config.K_FF_EDGE_PANEL_BOOST, Boolean.TRUE);
    bk43In.put("oauth_access_enc", "enc1:secret");
    bk43In.put("chatgpt_fallback_token", "sk-secret");
    java.util.Map<String, Object> bk43Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bk43In));
    check("v4.3 backup: exports v4.3 boolean keys and excludes OAuth/API secrets",
        Boolean.TRUE.equals(bk43Out.get(Config.K_LIVE_EFFECT_GS))
        && Boolean.TRUE.equals(bk43Out.get(Config.K_GALLERY_ZOOM_ENHANCER))
        && Boolean.TRUE.equals(bk43Out.get(Config.K_SMART_VIEW))
        && Boolean.TRUE.equals(bk43Out.get(Config.K_FF_EDGE_PANEL_BOOST))
        && !bk43Out.containsKey("oauth_access_enc")
        && !bk43Out.containsKey("chatgpt_fallback_token"));

    String pkceVerifier = ChatGptOAuthHelper.generateCodeVerifier();
    String pkceChallenge = ChatGptOAuthHelper.computeCodeChallengeS256(pkceVerifier);
    String authUrl = ChatGptOAuthHelper.buildAuthorizeUrl(45678, "st_123", pkceChallenge);
    java.util.Map<String, String> cbParams = ChatGptOAuthHelper.parseCallbackQuery(
        "GET /callback?code=ac_xyz&state=st_123 HTTP/1.1");
    String fakeJwtHeader = java.util.Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"alg\":\"none\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String fakeJwtPayload = java.util.Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"email\":\"user@example.com\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String fakeTokJson = "{\"access_token\":\"at_123\",\"refresh_token\":\"rt_456\",\"client_id\":\"oaiapp_789\","
        + "\"expires_in\":3600,\"id_token\":\"" + fakeJwtHeader + "." + fakeJwtPayload + ".sig\"}";
    ChatGptOAuthHelper.TokenResult trOk = ChatGptOAuthHelper.parseTokenResponse(200, fakeTokJson, "dynamic_agent_client", 1000L);
    String sseBody = "event: response.output_text.delta\n"
        + "data: {\"type\":\"response.output_text.delta\",\"delta\":\"{\\\"replies\\\":[\\\"Sure\\\"\"}\n\n"
        + "event: response.output_text.delta\n"
        + "data: {\"type\":\"response.output_text.delta\",\"delta\":\",\\\"On my way\\\",\\\"Sounds good\\\"]}\"}\n\n"
        + "data: [DONE]\n";
    String reqJson = ChatGptFallbackClient.buildResponsesPayload("gpt-5.4-mini", "sys", "hi");
    check("v4.3 chatgpt: PKCE/OAuth/SSE/vault defaults & Collections OAuth probe work cleanly",
        !ChatGptAuthStore.defaultFallbackEnabled()
        && ChatGptAuthStore.defaultGemmaFirst()
        && !ChatGptAuthStore.isConsentAndFallbackEnabled(true, false)
        && ChatGptAuthStore.isConsentAndFallbackEnabled(true, true)
        && "sk-ab••••cdef".equals(ChatGptAuthStore.maskSecret("sk-abc12345cdef"))
        && pkceVerifier.length() >= 43 && pkceChallenge.length() >= 43
        && authUrl.contains("https://auth.openai.com/api/accounts/authorize")
        && authUrl.contains("chatgpt.tokens.use.direct")
        && authUrl.contains("code_challenge_method=S256")
        && "ac_xyz".equals(cbParams.get("code")) && "st_123".equals(cbParams.get("state"))
        && trOk.ok && "oaiapp_789".equals(trOk.clientId) && trOk.expiresAtMs == 3601000L
        && "u***@example.com".equals(trOk.accountLabel)
        && reqJson.contains("\"store\":false") && reqJson.contains("\"stream\":true")
        && "{\"replies\":[\"Sure\",\"On my way\",\"Sounds good\"]}".equals(
            ChatGptFallbackClient.extractTextFromResponsesBody(sseBody))
        && CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH.equals(
            CollectionsKeyStore.normalizeProvider(CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH))
        && CollectionsKeyStore.presetModelsFor(CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH).contains("gpt-5.4-mini")
        && "https://api.openai.com/v1/models".equals(
            CollectionsAiClient.buildProbeUrl(CollectionsKeyStore.PROVIDER_CHATGPT_OAUTH, "gpt-5.4-mini", "")));

    // ==================== v4.3.1 COMPATIBILITY & GALAXY LABS NON-CLASH CHECKS ====================
    java.util.Set<String> diagSet431 = new java.util.HashSet<>(java.util.Arrays.asList(Config.DIAGNOSTIC_PACKAGES));
    check("v4.3.1 config: Gallery Live Wallpapers keys, matchers, model/version guards, and 18+2 APKs registered",
        "gallery_live_wallpaper".equals(Config.K_GALLERY_LIVE_WALLPAPER)
        && !Config.D_GALLERY_LIVE_WALLPAPER
        && "SEC_FLOATING_FEATURE_FRAMEWORK_SUPPORT_AI_BRIEF_FOR_UT".equals(Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT)
        && Config.isGalleryLiveWallpaperFeatureName("SUPPORT_LIVE_EFFECT_WALLPAPER")
        && Config.isGalleryLiveWallpaperFeatureName("USE_SET_AS_VIDEO_WALLPAPER")
        && !Config.isGalleryLiveWallpaperFeatureName("SUPPORT_REMASTER_ZOOM_ENHANCER")
        && Config.isGalleryLiveWallpaperTarget("com.sec.android.gallery3d")
        && Config.isGalleryLiveWallpaperTarget("com.samsung.android.app.dressroom")
        && Config.isGalleryLiveWallpaperTarget("com.samsung.android.wallpaper.live")
        && Config.shouldSkipModelSpoof("com.sec.android.app.camera")
        && Config.shouldSkipModelSpoof("com.samsung.android.app.galaxyraw")
        && Config.shouldSkipModelSpoof("com.samsung.android.imageenhancer")
        && !Config.shouldSkipModelSpoof("com.samsung.android.calendar")
        && Config.shouldSkipVersionSpoof("com.samsung.android.calendar")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.contacts")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.galaxyraw")
        && Config.shouldSkipVersionSpoof("com.samsung.android.imageenhancer")
        && Config.shouldSkipVersionSpoof("com.samsung.wearable.fit4plugin")
        && Config.shouldSkipVersionSpoof("com.samsung.android.galaxypremium")
        && Config.shouldSkipVersionSpoof("com.samsung.accessory.budsunitemgr")
        && Config.isObjectEraserTarget("com.samsung.android.imageenhancer")
        && "photoeditor".equals(Config.presetFor("com.samsung.android.imageenhancer"))
        && "samsungapps".equals(Config.presetFor("com.samsung.android.calendar"))
        && "samsungapps".equals(Config.presetFor("com.samsung.android.app.contacts"))
        && "samsungapps".equals(Config.presetFor("com.samsung.android.app.galaxyraw"))
        && "samsungapps".equals(Config.presetFor("com.samsung.wearable.fit4plugin"))
        && "samsungapps".equals(Config.presetFor("com.samsung.android.galaxypremium"))
        && "samsungapps".equals(Config.presetFor("com.samsung.accessory.budsunitemgr"))
        && diagSet431.contains("com.samsung.android.calendar")
        && diagSet431.contains("com.samsung.android.app.contacts")
        && diagSet431.contains("com.samsung.android.app.galaxyraw")
        && diagSet431.contains("com.samsung.android.imageenhancer")
        && diagSet431.contains("com.samsung.wearable.fit4plugin")
        && diagSet431.contains("com.samsung.android.galaxypremium")
        && diagSet431.contains("com.samsung.accessory.budsunitemgr")
        && diagSet431.contains("com.samsung.android.wallpaper.content.signature.infinity1")
        && diagSet431.contains("com.samsung.android.wallpaper.content.signature.dex_image1"));

    check("v4.3.1 ff: Gallery Live Wallpapers merges VIDEO + 3DPHOTO cleanly and supports latest APKs",
        "FRAME,IMAGE,VIDEO".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_LOCKSCREEN_WALLPAPER_STYLE, 20271,
                true, false, false, false, false,
                "com.sec.android.gallery3d", "FRAME,IMAGE", false, false, false, true))
        && "FRAME,VIDEO,GENWEATHER".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_LOCKSCREEN_WALLPAPER_STYLE, 20271,
                true, false, false, false, true,
                "com.samsung.android.app.dressroom", "FRAME", false, false, false, true))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO, 20271,
                true, false, false, false, false,
                "com.sec.android.gallery3d", null, false, false, false, true))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_VIEW, 20271,
                true, false, false, false, false,
                "com.samsung.android.wallpaper.live", null, false, false, false, true))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT, 20271,
                true, false, false, false, false, "com.sec.android.app.sbrowser"))
        && Integer.valueOf(5).equals(Config.resolveFloatingFeature(
                "getInt", Config.FF_VISION_IMAGE_TRANSLATION_OVERLAY, 20271,
                true, false, false, false, false, "com.sec.android.app.sbrowser"))
        && "sep_basic".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_COMMON_SEP_CATEGORY, 20271,
                true, false, false, false, false, "com.sec.android.app.sbrowser"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT, 20271,
                true, false, false, true, false, "com.sec.android.app.shealth"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_GENAI_C2PA, 20271,
                true, false, false, true, false, "com.sec.android.app.shealth"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT, 20271,
                true, false, false, false, true, "com.samsung.android.smartsuggestions"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_GENAI_C2PA, 20271,
                true, false, true, false, false, "com.sec.android.app.voicenote"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_COMMON_SUPPORT_BIXBY, 20271,
                true, false, false, false, false, "com.samsung.android.app.galaxyraw"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_GENAI_C2PA, 20271,
                true, false, false, false, false, "com.samsung.android.app.galaxyraw"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_COMMON_AI_AGENT, 20271,
                true, false, false, false, false, "com.samsung.accessory.budsunitemgr"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_COMMON_SUPPORT_BIXBY, 20271,
                true, false, false, false, false, "com.samsung.accessory.budsunitemgr"))
        && "NPU,unifiedclipper,foundational_segmentation".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_VIDEO_CLIPPING_MODE, 20271,
                true, true, false, false, false, "com.samsung.android.imageenhancer"))
        && "1.9,4".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_SAIV_CONFIG_AI_REVITAL_VERSION, 20271,
                true, true, false, false, false, "com.samsung.android.imageenhancer"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_COMMON_SUPPORT_BIXBY, 20271,
                true, false, false, false, false, "com.samsung.android.app.contacts"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature(
                "getBoolean", Config.FF_FRAMEWORK_PDC, 20271,
                true, false, false, false, false, "com.samsung.android.app.contacts"))
        && "0.81".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_GENAI_LLM_VERSION, 20271,
                true, false, false, false, false, "com.samsung.android.app.contacts"))
        && "sep_basic".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_COMMON_SEP_CATEGORY, 20271,
                true, false, false, false, false, "com.samsung.android.app.contacts"))
        && "".equals(Config.resolveFloatingFeature(
                "getString", Config.FF_COMMON_AWESOME_INTEL, 20271,
                true, false, false, false, false, "com.samsung.android.app.contacts")));

    java.util.Map<String, Object> glActivePrefs = new java.util.LinkedHashMap<>();
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_ENABLED, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_SPOOF_BOOT, "boot-uuid-1");
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_DRESSROOM_S27_WALLPAPERS, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_GALLERY_ZOOM, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_CALENDAR_EVENTS, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_VOICE_SCHEDULE, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, Boolean.TRUE);
    glActivePrefs.put(GalaxyLabsOverlapHelper.KEY_PREMIUM_ENTRY, Boolean.TRUE);

    java.util.Map<String, Object> glMasterOffPrefs = new java.util.LinkedHashMap<>(glActivePrefs);
    glMasterOffPrefs.put(GalaxyLabsOverlapHelper.KEY_ENABLED, Boolean.FALSE);

    GalaxyLabsOverlapHelper.OverlapReport glRepOn =
        GalaxyLabsOverlapHelper.inspect(true, glActivePrefs, true, "boot-uuid-1");
    GalaxyLabsOverlapHelper.OverlapReport glRepStaleBoot =
        GalaxyLabsOverlapHelper.inspect(true, glActivePrefs, false, "boot-uuid-2");
    GalaxyLabsOverlapHelper.OverlapReport glRepMasterOff =
        GalaxyLabsOverlapHelper.inspect(true, glMasterOffPrefs, false, "boot-uuid-1");

    String[] calProjNeedPatch = new String[]{"_id", "cal_sync6", "calendar_displayName"};
    boolean calPatchedFirst = SpoofHooks.patchCalSync6Projection(calProjNeedPatch);
    boolean calPatchedSecond = SpoofHooks.patchCalSync6Projection(calProjNeedPatch);
    String[] calProjAlreadyPatched = new String[]{"_id", "NULL AS cal_sync6", "calendar_displayName"};
    boolean calYieldAlready = SpoofHooks.patchCalSync6Projection(calProjAlreadyPatched);
    java.util.List<String> galleryLiveSuites = SpoofHooks.activeAiSuites(
        "com.sec.android.gallery3d", true, false, false, false, false, false, true);

    check("v4.3.1 galaxylabs & spoofhooks: overlap inspection, master switch, boot_id, yield guards, and cal_sync6 idempotency",
        glRepOn.hasAnyOverlap() && glRepOn.overlapsLiveWallpaper()
        && glRepOn.overlapsZoomEnhancer() && glRepOn.overlapsCalendar()
        && glRepOn.overlapsVoiceSchedule() && glRepOn.overlapsGalaxyRaw()
        && glRepOn.overlapsKey(GalaxyLabsOverlapHelper.KEY_PREMIUM_ENTRY)
        && glRepOn.describeSummary().contains("dressroom.s27wallpapers")
        && !glRepStaleBoot.overlapsKey(GalaxyLabsOverlapHelper.KEY_PREMIUM_ENTRY)
        && !glRepMasterOff.hasAnyOverlap() && !glRepMasterOff.masterEnabled
        && GalaxyLabsOverlapHelper.shouldYieldInHook(
            GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, glActivePrefs, false, "boot-uuid-1", Boolean.TRUE, Boolean.FALSE)
        && GalaxyLabsOverlapHelper.shouldYieldInHook(
            GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, java.util.Collections.emptyMap(), false, "", Boolean.FALSE, Boolean.FALSE)
        && !GalaxyLabsOverlapHelper.shouldYieldInHook(
            GalaxyLabsOverlapHelper.KEY_RAW_DEVICE, java.util.Collections.emptyMap(), false, "", Boolean.TRUE, Boolean.FALSE)
        && GalaxyLabsOverlapHelper.shouldYieldInHook(
            GalaxyLabsOverlapHelper.KEY_DRESSROOM_S27_WALLPAPERS, java.util.Collections.emptyMap(), true, "", Boolean.FALSE, Boolean.TRUE)
        && calPatchedFirst && "NULL AS cal_sync6".equals(calProjNeedPatch[1])
        && !calPatchedSecond && !calYieldAlready
        && galleryLiveSuites.contains("gallery_live_wallpaper"));

    CompatChecker.DeviceSnapshot snap431 = new CompatChecker.DeviceSnapshot(
        37, 90500, 20271, "6.3.50", "5.0.10.86", "1.0.00.60", false, "3.9.10.15",
        true, true, true, true, true,
        "5.9.50.10", "21.5.96.15", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.2.0.061", "4.0", "2.3", "1.0", "7.4.02.9", "1.0",
        null, 37, "17", true, true, true, "sep_basic", false, "1.0.00.75",
        "1.0", "1.0", "8.0", true, "panel",
        "31.0.2.58", "12.8.05.36", "16.4.50.3", "6.0.04.4", "17.5.00.21",
        "2.2.18.26121051", "1.0.00.46", "9.5.00.2704",
        java.util.Arrays.asList(
            "com.samsung.android.wallpaper.content.signature.infinity1:on4.1010",
            "com.samsung.android.wallpaper.content.signature.dex_image5:on34.1004"));
    java.util.List<CompatChecker.CompanionRequirement> comp431 = CompatChecker.companionRequirements(snap431);
    CompatChecker.CompanionRequirement sigReq = null;
    for (CompatChecker.CompanionRequirement cr : comp431) {
      if ("com.samsung.android.wallpaper.content.signature.infinity1".equals(cr.packageName)) sigReq = cr;
    }
    java.util.List<CompatChecker.ScopeEntry> liveWpScope = CompatChecker.buildScopeChecklist(
        new java.util.HashSet<>(java.util.Arrays.asList(Config.PKG, "com.sec.android.gallery3d")),
        java.util.Collections.emptySet(), false, false, false, false, false, false, false, false, false, true);
    java.util.Set<String> liveWpPkgs = new java.util.HashSet<>();
    for (CompatChecker.ScopeEntry se : liveWpScope) liveWpPkgs.add(se.packageName);

    RestartHelper.PrefsSnapshot snapLiveWpOff = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot snapLiveWpOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, true);
    RestartHelper.RestartPlan planLiveWp = RestartHelper.computePlan(snapLiveWpOff, snapLiveWpOn);

    RestartHelper.PrefsSnapshot snapEraser431 = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, true, false, false, false, false, false, false, false);
    RestartHelper.RestartPlan planEraser431 = RestartHelper.computePlan(snapLiveWpOff, snapEraser431);

    java.util.Map<String, Object> bk431In = new java.util.LinkedHashMap<>();
    bk431In.put(Config.K_GALLERY_LIVE_WALLPAPER, Boolean.TRUE);
    java.util.Map<String, Object> bk431Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bk431In));

    for (String theme : new String[]{"values", "values-night"}) {
        String style = java.nio.file.Files.readString(java.nio.file.Paths.get("app/res", theme, "styles.xml"));
        check("overflow: dedicated background and high opacity in " + theme,
            style.contains("name=\"actionOverflowMenuStyle\">@style/Widget.FeaturesUnlocker.Overflow")
            && style.contains("name=\"android:popupBackground\">@drawable/overflow_clear_panel")
            && style.contains("name=\"overflow_panel_fill\">#FA"));
    }
    String mainManifest = new String(java.nio.file.Files.readAllBytes(
        java.nio.file.Paths.get("app", "AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
    String fullManifest = new String(java.nio.file.Files.readAllBytes(
        java.nio.file.Paths.get("app", "src", "full", "AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
    int activePermCount = 0;
    for (String mXml : new String[]{mainManifest, fullManifest}) {
      java.util.regex.Matcher pm = java.util.regex.Pattern.compile("<uses-permission\\b[^>]*>").matcher(mXml);
      while (pm.find()) {
        if (!pm.group().contains("tools:node=\"remove\"")) activePermCount++;
      }
    }

    check("Shizuku provider protected and Full only",
        fullManifest.contains("rikka.shizuku.ShizukuProvider")
        && fullManifest.contains("android:permission=\"android.permission.INTERACT_ACROSS_USERS_FULL\"")
        && fullManifest.contains("moe.shizuku.privileged.api")
        && !mainManifest.contains("shizuku")
        && !java.nio.file.Files.readString(java.nio.file.Paths.get("app/src/play/AndroidManifest.xml")).contains("shizuku"));
    check("v4.3.1 compat, manifest, restart, backup & friendly names: seven direct permissions before merging the Shizuku provider, optional signature packs work",
        comp431.size() == 26
        && sigReq != null && sigReq.installed && sigReq.compatibleWithDevice
        && "2/10 installed (infinity1, dex_image5)".equals(sigReq.installedVersion)
        && CompatChecker.summarizeSignatureWallpaperPacks(java.util.Collections.emptyList()) == null
        && liveWpPkgs.contains("com.sec.android.gallery3d")
        && liveWpPkgs.contains("com.samsung.android.app.dressroom")
        && liveWpPkgs.contains("com.samsung.android.wallpaper.live")
        && "Calendar".equals(HomeUiState.friendlyPackageName("com.samsung.android.calendar"))
        && "Contacts".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.contacts"))
        && "Expert RAW".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.galaxyraw"))
        && "Galaxy Enhance-X".equals(HomeUiState.friendlyPackageName("com.samsung.android.imageenhancer"))
        && "Galaxy Fit4 Plugin".equals(HomeUiState.friendlyPackageName("com.samsung.wearable.fit4plugin"))
        && "Galaxy Premium".equals(HomeUiState.friendlyPackageName("com.samsung.android.galaxypremium"))
        && "Galaxy Buds Manager".equals(HomeUiState.friendlyPackageName("com.samsung.accessory.budsunitemgr"))
        && planLiveWp.packagesToForceStop.contains("com.sec.android.gallery3d")
        && planLiveWp.packagesToForceStop.contains("com.samsung.android.app.dressroom")
        && planLiveWp.packagesToForceStop.contains("com.samsung.android.wallpaper.live")
        && planEraser431.packagesToForceStop.contains("com.samsung.android.imageenhancer")
        && Boolean.TRUE.equals(bk431Out.get(Config.K_GALLERY_LIVE_WALLPAPER))
        && activePermCount == 7
        && fullManifest.contains("android.permission.REQUEST_INSTALL_PACKAGES")
        && !mainManifest.contains("REQUEST_INSTALL_PACKAGES")
        && !java.nio.file.Files.readString(java.nio.file.Paths.get("app/src/play/AndroidManifest.xml")).contains("REQUEST_INSTALL_PACKAGES")
        && fullManifest.contains("android.permission.ACCESS_NETWORK_STATE")
        && fullManifest.contains("android.permission.RECEIVE_BOOT_COMPLETED")
        && !mainManifest.contains("android.permission.RECEIVE_BOOT_COMPLETED")
        && !mainManifest.contains("android.permission.ACCESS_NETWORK_STATE")
        && mainManifest.contains("android.permission.POST_NOTIFICATIONS")
        && mainManifest.contains("android.permission.INTERNET")
        && mainManifest.contains("android.permission.VIBRATE")
        && fullManifest.contains("${applicationId}.permission.SYSUI_BRIDGE"));
    check("Full keeps its identity and excludes the separate preview from restarts and hooks",
        Config.PKG.equals("uk.localresearch.oneuimodule2") && Config.D_ENABLED && !Config.IS_PREVIEW
        && Config.isBlocked(Config.PKG_PREVIEW, Config.PKG_PREVIEW)
        && !RestartHelper.isSafePackageToStop(Config.PKG_PREVIEW)
        && !Config.isSelfTestProcess(Config.PKG_PREVIEW, Config.PKG_PREVIEW + ":spoofcheck"));

    // v4.4.0: Dedicated Edge panel toggle, hooks, System UI resolver, Restart, PendingRestartStore, Backup & Scope
    check("v4.4 Config edge panel keys, targets, preset & blocked safety",
        "edge_panel".equals(Config.K_EDGE_PANEL)
        && !Config.D_EDGE_PANEL
        && Config.isEdgePanelTarget("com.samsung.android.app.taskedge")
        && Config.isEdgePanelTarget("com.samsung.android.app.clipboardedge")
        && Config.isEdgePanelTarget("com.samsung.android.app.appsedge")
        && Config.isEdgePanelTarget("com.samsung.android.app.cocktailbarservice")
        && !Config.isEdgePanelTarget("com.sec.android.app.launcher")
        && !Config.isEdgePanelTarget("com.android.settings")
        && Config.isBlocked("com.sec.android.app.launcher", "com.sec.android.app.launcher")
        && Config.isBlocked("com.android.settings", "com.android.settings")
        && Config.PRESETS.containsKey("edge_panel")
        && Config.shouldSkipVersionSpoof("com.samsung.android.app.taskedge"));

    check("v4.4 resolveFloatingFeature & resolveHeadlineFloatingFeature edge panel isolation",
        "landscape,panel".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_COMMON_CONFIG_EDGE, 20271, true, false, false, false, false,
            "com.samsung.android.app.taskedge", "landscape,-edge_panel", false, false, false, false, true))
        && Config.resolveFloatingFeature(
            "getString", Config.FF_COMMON_CONFIG_EDGE, 20271, true, false, false, false, false,
            "com.samsung.android.app.taskedge", "panel,landscape", false, false, false, false, true) == null
        && "frame_effect".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_SYSUI_EDGELIGHTING_FRAME_EFFECT, 20271, true, false, false, false, false,
            "com.samsung.android.app.taskedge", "", false, false, false, false, true))
        && Config.resolveFloatingFeature(
            "getString", Config.FF_COMMON_CONFIG_EDGE, 20271, true, false, false, false, false,
            "com.sec.android.app.camera", "off", false, false, false, false, true) == null
        && "panel".equals(Config.resolveHeadlineFloatingFeature(
            "getString", Config.FF_COMMON_CONFIG_EDGE, false, false, true, 20271, "off"))
        && "frame_effect".equals(Config.resolveHeadlineFloatingFeature(
            "getString", Config.FF_SYSUI_EDGELIGHTING_FRAME_EFFECT, false, false, true, 20271, null))
        && Config.resolveHeadlineFloatingFeature(
            "getString", Config.FF_COMMON_CONFIG_EDGE, false, false, false, 20271, "off") == null
        && SpoofHooks.activeAiSuites("com.samsung.android.app.taskedge", true, false, false, false, false, false, false, true).contains("edge_panel"));

    java.util.List<CompatChecker.ScopeEntry> edgeScope = CompatChecker.buildScopeChecklist(
        new java.util.HashSet<>(java.util.Arrays.asList(
            Config.PKG, "com.samsung.android.app.taskedge", "com.samsung.android.app.clipboardedge")),
        java.util.Collections.emptySet(), false, false, false, false, false, false,
        false, false, false, false, true);
    java.util.Set<String> edgeScopePkgs = new java.util.HashSet<>();
    for (CompatChecker.ScopeEntry se : edgeScope) edgeScopePkgs.add(se.packageName);
    RestartHelper.PrefsSnapshot snapEdgeOff = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot snapEdgeOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, true, true);
    RestartHelper.RestartPlan planEdge = RestartHelper.computePlan(snapEdgeOff, snapEdgeOn);
    String edgePendingJson = PendingRestartStore.serializeSnapshot(snapEdgeOn);
    RestartHelper.PrefsSnapshot edgeDeser = PendingRestartStore.deserializeSnapshot(edgePendingJson);
    java.util.Map<String, Object> bk44In = new java.util.LinkedHashMap<>();
    bk44In.put(Config.K_EDGE_PANEL, Boolean.TRUE);
    java.util.Map<String, Object> bk44Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bk44In));
    check("v4.4 scope, restart, pending store, backup & friendly names for edge panel",
        edgeScopePkgs.contains("com.android.systemui")
        && edgeScopePkgs.contains("com.samsung.android.app.taskedge")
        && edgeScopePkgs.contains("com.samsung.android.app.clipboardedge")
        && !edgeScopePkgs.contains("com.sec.android.app.launcher")
        && planEdge.packagesToForceStop.contains("com.samsung.android.app.taskedge")
        && planEdge.packagesToForceStop.contains("com.samsung.android.app.clipboardedge")
        && !planEdge.needsSystemUiRestart
        && edgeDeser != null && edgeDeser.galleryLiveWallpaper && edgeDeser.edgePanel
        && Boolean.TRUE.equals(bk44Out.get(Config.K_EDGE_PANEL))
        && "Tasks Edge".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.taskedge"))
        && "Clipboard Edge".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.clipboardedge"))
        && "Edge Panels".equals(HomeUiState.friendlyPackageName("com.samsung.android.app.cocktailbarservice")));

    // v4.6.0: Zoom Enhancer crash safety, Call Recording CSC, Gallery Shorts region override,
    // Beta 3 safe floating features, Honeyboard safety, SpoofHooks summary, module.prop & AppTopic search hardening
    CompatChecker.DeviceSnapshot s26uBeta3 = new CompatChecker.DeviceSnapshot(
        37, 90500, 20271, "6.3.50", "5.0.10.86", "1.0.00.60", false, "4.0.12.0",
        true, true, true, true, true,
        "5.9.50.10", "21.5.96.15", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.2.0.061", "4.0", "2.3", "1.0", "7.4.02.9", "1.0",
        null, 37, "17", true, true, true, "sep_basic", false, "1.0.00.75",
        "1.0", "1.0", "8.0", true, "panel");
    java.util.Map<String, Object> autoBeta3 = CompatChecker.computeAutoSetupPrefs(s26uBeta3);
    java.util.List<CompatChecker.DiagnosticTip> zoomOffTips = CompatChecker.diagnoseIssues(
        s26uBeta3, true, false, true, false, false, pBase, false, false);
    java.util.List<CompatChecker.DiagnosticTip> zoomOnTips = CompatChecker.diagnoseIssues(
        s26uBeta3, true, false, true, false, false, pBase, false, true);
    boolean hasZoomWarnOff = zoomOffTips.stream().anyMatch(t -> t.title.contains("Zoom Enhancer"));
    boolean hasZoomWarnOn = zoomOnTips.stream().anyMatch(t -> "warn".equals(t.severity)
        && "Zoom Enhancer enabled (Gallery crash risk)".equals(t.title)
        && t.detail.contains("AI.zoom_enhancer")
        && t.detail.contains("ZOOM_2K"));
    java.util.Map<String, Object> bkZoomOn = new java.util.LinkedHashMap<>();
    bkZoomOn.put(Config.K_GALLERY_ZOOM_ENHANCER, Boolean.TRUE);
    java.util.Map<String, Object> bkZoomOff = new java.util.LinkedHashMap<>();
    bkZoomOff.put(Config.K_GALLERY_ZOOM_ENHANCER, Boolean.FALSE);
    RestartHelper.PrefsSnapshot snapZoomOff = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot snapZoomOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, true, false, false, false);
    RestartHelper.RestartPlan planZoomRecovery = RestartHelper.computePlan(snapZoomOn, snapZoomOff);
    check("v4.6 zoom safety: default off, auto-setup off, diagnoseIssues warning, ZOOM_2K independence, backup warning & recovery targets",
        !Config.D_GALLERY_ZOOM_ENHANCER
        && !Boolean.TRUE.equals(autoBeta3.get(Config.K_GALLERY_ZOOM_ENHANCER))
        && !hasZoomWarnOff
        && hasZoomWarnOn
        && Config.resolveFloatingFeature(
            "getString", Config.FF_SAIV_CONFIG_UPSCALE_CAMERA_ZOOM_ENHANCE_RANGE, 20271, true, true, false, false, false,
            "com.sec.android.gallery3d", null, false, false, false) == null
        && SettingsBackupHelper.hasZoomEnhancerWarning(bkZoomOn)
        && !SettingsBackupHelper.hasZoomEnhancerWarning(bkZoomOff)
        && !SettingsBackupHelper.hasZoomEnhancerWarning(null)
        && planZoomRecovery.packagesToForceStop.contains("com.sec.android.gallery3d")
        && planZoomRecovery.packagesToForceStop.contains("com.samsung.android.photoremasterservice"));

    java.util.Map<String, Object> bkV46In = new java.util.LinkedHashMap<>();
    bkV46In.put(Config.K_CALL_RECORDING_OTHER_APPS, Boolean.TRUE);
    bkV46In.put(Config.K_GALLERY_SHORTS_COUNTRY, Boolean.TRUE);
    java.util.Map<String, Object> bkV46Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bkV46In));
    RestartHelper.PrefsSnapshot snapV46Off = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot snapV46CallOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, true, false);
    RestartHelper.PrefsSnapshot snapV46ShortsOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, true);
    RestartHelper.RestartPlan planCallRec = RestartHelper.computePlan(snapV46Off, snapV46CallOn);
    RestartHelper.RestartPlan planShorts = RestartHelper.computePlan(snapV46Off, snapV46ShortsOn);
    RestartHelper.PrefsSnapshot v46Deser = PendingRestartStore.deserializeSnapshot(
        PendingRestartStore.serializeSnapshot(new RestartHelper.PrefsSnapshot(
            true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
            "", "", false, pBase, false, false, false, false, false, false, false, false, false, true, true)));
    check("v4.6 call recording CSC & shorts country: defaults, targets, resolver, backup & restart round-trip",
        "call_recording_other_apps".equals(Config.K_CALL_RECORDING_OTHER_APPS)
        && !Config.D_CALL_RECORDING_OTHER_APPS
        && "gallery_shorts_country".equals(Config.K_GALLERY_SHORTS_COUNTRY)
        && !Config.D_GALLERY_SHORTS_COUNTRY
        && Config.isCallRecordingTarget("com.samsung.android.app.telephonyui")
        && Config.isCallRecordingTarget("com.samsung.android.dialer")
        && Config.isCallRecordingTarget("com.samsung.android.incallui")
        && Config.isCallRecordingTarget("com.sec.android.app.voicenote")
        && Config.isCallRecordingTarget("com.samsung.android.callassistant")
        && !Config.isCallRecordingTarget("com.sec.android.gallery3d")
        && !Config.isCallRecordingTarget("com.android.settings")
        && Config.isMoreAiTarget("com.samsung.android.dialer")
        && Config.shouldSkipVersionSpoof("com.samsung.android.dialer")
        && "galaxy_ai_more".equals(Config.presetFor("com.samsung.android.dialer"))
        && Config.resolveCscFeature("com.samsung.android.app.telephonyui", Config.CSC_VOICE_CALL_CONFIG_RECORDING, "", false) == null
        && Config.resolveCscFeature("com.sec.android.gallery3d", Config.CSC_VOICE_CALL_CONFIG_RECORDING, "", true) == null
        && Config.resolveCscFeature("com.samsung.android.app.telephonyui", Config.CSC_VOICE_CALL_CONFIG_RECORDING, "RecordingAllowed", true) == null
        && Config.resolveCscFeature("com.samsung.android.app.telephonyui", Config.CSC_VOICE_CALL_CONFIG_RECORDING, "RecordingAllowedByMenu", true) == null
        && Config.DEFAULT_VOICE_CALL_CONFIG_RECORDING.equals(
            Config.resolveCscFeature("com.samsung.android.dialer", Config.CSC_VOICE_CALL_CONFIG_RECORDING, null, true))
        && Config.DEFAULT_VOICE_CALL_CONFIG_RECORDING.equals(
            Config.resolveCscFeature("com.samsung.android.app.telephonyui", Config.CSC_VOICE_CALL_CONFIG_RECORDING, "Disable", true))
        && Boolean.TRUE.equals(bkV46Out.get(Config.K_CALL_RECORDING_OTHER_APPS))
        && Boolean.TRUE.equals(bkV46Out.get(Config.K_GALLERY_SHORTS_COUNTRY))
        && planCallRec.packagesToForceStop.contains("com.samsung.android.app.telephonyui")
        && planCallRec.packagesToForceStop.contains("com.samsung.android.dialer")
        && planCallRec.packagesToForceStop.contains("com.samsung.android.incallui")
        && planCallRec.packagesToForceStop.contains("com.sec.android.app.voicenote")
        && planCallRec.packagesToForceStop.contains("com.samsung.android.callassistant")
        && planShorts.packagesToForceStop.contains("com.sec.android.gallery3d")
        && v46Deser != null && v46Deser.callRecordingOtherApps && v46Deser.galleryShortsCountry);

    String phoneUi = "com.samsung.android.app.telephonyui";
    check("scam region fills only an empty value, for the right key, app and language",
        "google_scam,en-GB".equals(Config.resolveScamSolution(phoneUi, Config.CSC_SCAM, "", "en", "GB"))
        && "google_scam,en-GB".equals(Config.resolveScamSolution("com.samsung.android.incallui", Config.CSC_SCAM, null, "en", "IE"))
        && "google_scam,fr-CA".equals(Config.resolveScamSolution(phoneUi, Config.CSC_SCAM, "", "fr", "CA"))
        && Config.resolveScamSolution(phoneUi, Config.CSC_SCAM, "", "pl", "PL") == null
        && Config.resolveScamSolution(phoneUi, Config.CSC_SCAM, "samsung_scam", "en", "GB") == null
        && Config.resolveScamSolution(phoneUi, Config.CSC_VOICE_CALL_CONFIG_RECORDING, "", "en", "GB") == null
        && Config.resolveScamSolution("com.sec.android.gallery3d", Config.CSC_SCAM, "", "en", "GB") == null);
    for (Config.CallGate gate : Config.CallGate.values()) {
      java.util.Map<String, Boolean> callOn = new java.util.LinkedHashMap<>(pBase);
      callOn.put(gate.key, true);
      RestartHelper.PrefsSnapshot callSnap = new RestartHelper.PrefsSnapshot(
          true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
          "", "", false, callOn, false, false, false, false, false, false, false, false, false, false, false);
      check(gate.key + " is opt-in, backed up, searchable and restarts only its own apps",
          !gate.applies(gate.packages[0], pBase) && gate.applies(gate.packages[0], callOn)
          && !gate.applies("com.sec.android.gallery3d", callOn)
          && Boolean.TRUE.equals(SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(
              java.util.Collections.singletonMap(gate.key, Boolean.TRUE))).get(gate.key))
          && FeatureSearch.find("region", false, java.util.Collections.emptyMap()).stream().anyMatch(f -> gate.key.equals(f.key))
          && new java.util.HashSet<>(RestartHelper.computePlan(snapV46Off, callSnap).packagesToForceStop)
              .equals(new java.util.HashSet<>(java.util.Arrays.asList(gate.packages)))
          && new java.util.HashSet<>(RestartHelper.computePlan(callSnap, snapV46Off).packagesToForceStop)
              .equals(new java.util.HashSet<>(java.util.Arrays.asList(gate.packages))));
    }

    String modulePropText = new String(
        java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/full/assets/ai-ff-fix/module.prop")),
        java.nio.charset.StandardCharsets.UTF_8);
    String arraysXmlText = new String(
        java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("app/src/full/res/values/arrays.xml")),
        java.nio.charset.StandardCharsets.UTF_8);
    check("v4.6 Beta 3 floating features, Honeyboard safety, module.prop & scope arrays",
        Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_SUPPORT_STELLA, 20271, true, false, false, false, false, "com.sec.android.gallery3d"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_GS, 20271, true, true, false, false, false, "com.sec.android.mimage.photoretouching"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_GS, 20271, true, false, false, false, false, "com.sec.android.mimage.photoretouching", null, true, false, false))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_SAIV_SUPPORT_3DPHOTO_GS, 20271, true, false, false, false, false, "com.sec.android.mimage.photoretouching") == null
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_MMFW_SUPPORT_VIDEOSERACH, 20271, true, true, false, false, false, "com.sec.android.gallery3d"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_MMFW_SUPPORT_HDR2SDR_MAX_8K, 20271, true, false, false, false, false, "com.sec.android.app.vepreload"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GALLERY_SUPPORT_LOG_CORRECT_COLOR, 20271, true, true, false, false, false, "com.sec.android.gallery3d"))
        && "RECAP".equals(Config.resolveFloatingFeature("getString", Config.FF_VISION_CONFIG_STORYGEN, 20271, true, true, false, false, false, "com.sec.android.gallery3d"))
        && "V1".equals(Config.resolveFloatingFeature("getString", Config.FF_VISION_CONFIG_SCENE_TEXT_INPAINTING_VERSION, 20271, true, true, false, false, false, "com.sec.android.mimage.photoretouching"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_VISION_SUPPORT_AI_MY_FAVORITE_CONTENTS, 20271, true, false, false, false, true, "com.samsung.android.app.memory"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_CAMERA_SUPPORT_AIFRC, 20271, true, false, false, false, false, "com.sec.android.app.vepreload"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_CAMERA_SUPPORT_GALLERY_LR, 20271, true, true, false, false, false, "com.sec.android.gallery3d"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_SIP_SUPPORT_EMOJI_SHORTCUT, 20271, true, false, true, false, false, "com.samsung.android.honeyboard"))
        && Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, false, false, "com.samsung.android.honeyboard") == null
        && Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, false, false, "com.samsung.android.honeyboard") == null
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_BIXBY_SUPPORT_VOICE_TO_TEXT_MESSAGE, 20271, true, false, true, false, false, "com.samsung.android.bixby.agent"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_SUPPORT_IMAGE_CLIPPER, 20271, true, false, false, false, false, "com.samsung.android.app.smartcapture"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_AUDIO_SUPPORT_MULTI_DEVICE_SOUND, 20271, true, false, false, false, false, "com.sec.android.app.soundalive"))
        && modulePropText.contains("Patches 61 safe Galaxy AI flags")
        && arraysXmlText.contains("<item>com.sec.android.app.soundalive</item>")
        && arraysXmlText.contains("<item>com.samsung.android.app.notes</item>")
        && arraysXmlText.contains("<item>com.samsung.android.dialer</item>"));

    String edgeSummary = SpoofHooks.formatActiveSuitesSummary(
        "com.samsung.android.app.taskedge", "com.samsung.android.app.taskedge", true,
        true, 20271, false, false, false, false, false, false, true);
    check("v4.6 SpoofHooks 12-arg summary includes edge_panel & AppTopic null-safety/word-prefix matching",
        edgeSummary.contains("edge_panel")
        && AppTopic.GALLERY.matches(null, false, false)
        && !AppTopic.OTHER.matches("art", false, false)
        && !AppTopic.COLLECTION.matches("on", false, false)
        && !AppTopic.BRIEF.matches("he", false, false)
        && AppTopic.GALLERY.matches("photo", false, false)
        && AppTopic.GALLERY.matches("shorts", false, false)
        && AppTopic.GALLERY.matches("recompose", false, false)
        && AppTopic.GALLERY.matches("zoom", false, false)
        && AppTopic.CALLS.matches("call record", false, false)
        && AppTopic.CALLS.matches("other apps", false, false));

    // v4.6.2 (code 40): Merged TorchFixHelper Open Gate XML, Pro Scan, Gallery Smart Lasso & Search Summary,
    // GalaxyLabsOverlapHelper monitoring, SettingsBackupHelper, RestartHelper 30-arg & PendingRestartStore round-trip
    String sampleCamXml = "<resources>\n"
        + "    <local name=\"BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440\" value=\"false\" hdr=\"true\" apv=\"true\" supported-mode=\"video,pro_video\"/>\n"
        + "    <local name=\"FRONT_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440\" value=\"false\" hdr=\"true\" supported-mode=\"video,pro_video\"/>\n"
        + "</resources>\n";
    String camTorchOnly = TorchFixHelper.patchCameraFeatureXml(sampleCamXml, false);
    String camMerged = TorchFixHelper.patchCameraFeatureXml(sampleCamXml, true);
    String camMergedAgain = TorchFixHelper.patchCameraFeatureXml(camMerged, true);
    check("v4.6.2 TorchFixHelper: merged flashlight + Open Gate XML preserves attributes, leaves FRONT false, omits 4000X3000/4080X3060, idempotent",
        TorchFixHelper.hasFlashlightFlag(camTorchOnly)
        && !TorchFixHelper.hasOpenGateFlags(camTorchOnly)
        && camTorchOnly.contains("BACK_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440\" value=\"false\"")
        && TorchFixHelper.hasFlashlightFlag(camMerged)
        && TorchFixHelper.hasOpenGateFlags(camMerged)
        && camMerged.contains("value=\"true\" hdr=\"true\" apv=\"true\" supported-mode=\"video,pro_video\"")
        && camMerged.contains("name=\"FRONT_CAMCORDER_RESOLUTION_FEATURE_MAP_1920X1440\" value=\"false\"")
        && !camMerged.contains("4000X3000")
        && !camMerged.contains("4080X3060")
        && camMerged.equals(camMergedAgain));

    java.util.Map<String, Object> bk462In = new java.util.LinkedHashMap<>();
    bk462In.put(Config.K_CAMERA_OPEN_GATE, Boolean.TRUE);
    bk462In.put(Config.K_PRO_SCAN, Boolean.TRUE);
    bk462In.put(Config.K_GALLERY_SMART_LASSO, Boolean.TRUE);
    bk462In.put(Config.K_GALLERY_SEARCH_SUMMARY, Boolean.TRUE);
    java.util.Map<String, Object> bk462Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bk462In));
    RestartHelper.PrefsSnapshot snap462Off = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        false, false, false, false);
    RestartHelper.PrefsSnapshot snap462On = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        true, true, true, true);
    RestartHelper.RestartPlan plan462 = RestartHelper.computePlan(snap462Off, snap462On);
    RestartHelper.PrefsSnapshot deser462 = PendingRestartStore.deserializeSnapshot(
        PendingRestartStore.serializeSnapshot(snap462On));
    java.util.Map<String, Object> gl462Prefs = new java.util.LinkedHashMap<>();
    gl462Prefs.put(GalaxyLabsOverlapHelper.KEY_ENABLED, Boolean.TRUE);
    gl462Prefs.put(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE, Boolean.TRUE);
    gl462Prefs.put(GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN, Boolean.TRUE);
    GalaxyLabsOverlapHelper.OverlapReport rep462 = GalaxyLabsOverlapHelper.inspect(true, gl462Prefs, false, null);
    check("v4.6.2 Config, scope, overlap, backup & 30-arg RestartHelper/PendingRestartStore round-trip",
        !Config.D_CAMERA_OPEN_GATE && !Config.D_PRO_SCAN
        && !Config.D_GALLERY_SMART_LASSO && !Config.D_GALLERY_SEARCH_SUMMARY
        && Config.isGallerySmartLassoFeatureName("SUPPORT_SMART_LASSO_AND_ERASER")
        && Config.isGallerySearchSummaryFeatureName("SUPPORT_SEARCH_RESULT_SUMMARY")
        && Config.isProScanTarget(Config.PKG_VEX_SCANNER)
        && Config.isCameraOpenGateTarget("com.sec.android.app.camera")
        && Config.shouldSkipModelSpoof("com.sec.android.app.camera")
        && Config.shouldSkipVersionSpoof(Config.PKG_VEX_SCANNER)
        && arraysXmlText.contains("<item>com.samsung.android.app.vex.scanner</item>")
        && rep462.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_OPEN_GATE)
        && rep462.overlapsKey(GalaxyLabsOverlapHelper.KEY_CAMERA_PRO_SCAN)
        && Boolean.TRUE.equals(bk462Out.get(Config.K_CAMERA_OPEN_GATE))
        && Boolean.TRUE.equals(bk462Out.get(Config.K_PRO_SCAN))
        && Boolean.TRUE.equals(bk462Out.get(Config.K_GALLERY_SMART_LASSO))
        && Boolean.TRUE.equals(bk462Out.get(Config.K_GALLERY_SEARCH_SUMMARY))
        && plan462.packagesToForceStop.contains("com.sec.android.app.camera")
        && plan462.packagesToForceStop.contains(Config.PKG_VEX_SCANNER)
        && plan462.packagesToForceStop.contains("com.sec.android.gallery3d")
        && deser462 != null && deser462.cameraOpenGate && deser462.proScan
        && deser462.gallerySmartLasso && deser462.gallerySearchSummary);

    check("Gallery menu only supports the inspected app and build",
        !Config.D_GALLERY_AI_MENU && GalleryMenuPolicy.supported("com.sec.android.gallery3d",1600000047L)
        && !GalleryMenuPolicy.supported("com.android.settings",1600000047L)
        && !GalleryMenuPolicy.supported("com.sec.android.gallery3d",1600000046L)
        && !GalleryMenuPolicy.supported("com.sec.android.gallery3d",1600000048L));
    java.util.List<String> menuCalls = new java.util.ArrayList<>();
    java.util.function.Function<String, android.view.MenuItem> menuItem = name ->
        (android.view.MenuItem) java.lang.reflect.Proxy.newProxyInstance(ParseTest.class.getClassLoader(),
            new Class<?>[]{android.view.MenuItem.class}, (proxy, method, args) -> {
                menuCalls.add(name + "." + method.getName() + "=" + args[0]);
                return proxy;
            });
    android.view.MenuItem shortsAction = menuItem.apply("action"), shortsHint = menuItem.apply("hint");
    for (GalleryMenuPolicy.Shorts state : new GalleryMenuPolicy.Shorts[]{
        GalleryMenuPolicy.Shorts.UNCHANGED, GalleryMenuPolicy.Shorts.ACTION, GalleryMenuPolicy.Shorts.HINT}) {
      GalleryMenuHooks.showShorts(state, shortsAction, shortsHint);
    }
    check("Gallery restores both enabled and visible state only for the selected Shorts action",
        menuCalls.equals(java.util.Arrays.asList("action.setEnabled=true", "action.setVisible=true",
            "hint.setEnabled=true", "hint.setVisible=true")));
    check("Shorts needs native support, shows hints beyond the limits and ignores an empty selection",
        GalleryMenuPolicy.shorts(false,true,5) == GalleryMenuPolicy.Shorts.UNCHANGED
        && GalleryMenuPolicy.shorts(true,false,5) == GalleryMenuPolicy.Shorts.UNCHANGED
        && GalleryMenuPolicy.shorts(true,true,0) == GalleryMenuPolicy.Shorts.UNCHANGED
        && GalleryMenuPolicy.shorts(true,true,4) == GalleryMenuPolicy.Shorts.HINT
        && GalleryMenuPolicy.shorts(true,true,5) == GalleryMenuPolicy.Shorts.ACTION
        && GalleryMenuPolicy.shorts(true,true,30) == GalleryMenuPolicy.Shorts.ACTION
        && GalleryMenuPolicy.shorts(true,true,31) == GalleryMenuPolicy.Shorts.HINT);

    // v4.6.3 (code 41): Samsung Internet developer menu, Gallery Create Movie (STORYEDITOR=3), Weather PDE
    java.util.Map<String, Object> bk463In = new java.util.LinkedHashMap<>();
    bk463In.put(Config.K_BROWSER_DEV_MENU, Boolean.TRUE);
    bk463In.put(Config.K_GALLERY_CREATE_MOVIE, Boolean.TRUE);
    bk463In.put(Config.K_WEATHER_PDE, Boolean.TRUE);
    java.util.Map<String, Object> bk463Out = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(bk463In));
    RestartHelper.PrefsSnapshot snap463Off = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        false, false, false, false, false, false, false);
    RestartHelper.PrefsSnapshot snap463On = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        false, false, false, false, true, true, true);
    RestartHelper.RestartPlan plan463 = RestartHelper.computePlan(snap463Off, snap463On);
    RestartHelper.PrefsSnapshot menuOn = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        false, false, false, false, false, false, false, true, false);
    RestartHelper.PrefsSnapshot videoTab = new RestartHelper.PrefsSnapshot(
        true, 100000, 190000, true, true, true, 20271, false, false, "SM-S958B", "Galaxy S27 Ultra",
        "", "", false, pBase, false, false, false, false, false, false, false, false, false, false, false,
        false, false, false, false, false, false, false, false, true);
    RestartHelper.PrefsSnapshot videoSaved = PendingRestartStore.deserializeSnapshot(
        PendingRestartStore.serializeSnapshot(videoTab));
    check("Gen video UI targets only the inspected Photo Editor and keeps collage mode intact",
        GalleryMenuPolicy.supportsEditor(GalleryMenuPolicy.EDITOR,401200100L,"4.0.12.0")
        && !GalleryMenuPolicy.supportsEditor(GalleryMenuPolicy.PACKAGE,401200100L,"4.0.12.0")
        && !GalleryMenuPolicy.supportsEditor(GalleryMenuPolicy.EDITOR,401200101L,"4.0.12.0")
        && !GalleryMenuPolicy.supportsEditor(GalleryMenuPolicy.EDITOR,401200100L,"4.0.12.1")
        && !GalleryMenuPolicy.showVideoTab(3,null) && GalleryMenuPolicy.showVideoTab(4,null)
        && !GalleryMenuPolicy.showVideoTab(4,"collage_service") && !GalleryMenuPolicy.showVideoTab(5,"photo"));
    check("Gen video is opt-in, saved, searchable and schedules only an editor restart",
        !Config.D_VIDEO_TAB && !snap463Off.videoTab && videoSaved != null && videoSaved.videoTab
        && AppTopic.GALLERY.matches("gen video tab",false,false)
        && RestartHelper.computePlan(snap463Off, videoTab).packagesToForceStop
            .equals(java.util.Collections.singletonList(GalleryMenuPolicy.EDITOR))
        && RestartHelper.computePlan(videoTab, snap463Off).packagesToForceStop
            .equals(java.util.Collections.singletonList(GalleryMenuPolicy.EDITOR))
        && Boolean.TRUE.equals(SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(
            java.util.Collections.singletonMap(Config.K_VIDEO_TAB, Boolean.TRUE))).get(Config.K_VIDEO_TAB)));
    RestartHelper.PrefsSnapshot restoredMenu = PendingRestartStore.deserializeSnapshot(
        PendingRestartStore.serializeSnapshot(menuOn));
    check("Gallery menu backups and app-only restart work in both directions",
        !snap463Off.galleryAiMenu && restoredMenu != null && restoredMenu.galleryAiMenu
        && RestartHelper.computePlan(snap463Off, menuOn).packagesToForceStop.contains(GalleryMenuPolicy.PACKAGE)
        && RestartHelper.computePlan(menuOn, snap463Off).packagesToForceStop.contains(GalleryMenuPolicy.PACKAGE)
        && Boolean.TRUE.equals(SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(
            java.util.Collections.singletonMap(Config.K_GALLERY_AI_MENU, Boolean.TRUE))).get(Config.K_GALLERY_AI_MENU)));
    RestartHelper.PrefsSnapshot deser463 = PendingRestartStore.deserializeSnapshot(
        PendingRestartStore.serializeSnapshot(snap463On));
    java.util.Map<String, Object> gl463Prefs = new java.util.LinkedHashMap<>();
    gl463Prefs.put(GalaxyLabsOverlapHelper.KEY_ENABLED, Boolean.TRUE);
    gl463Prefs.put(GalaxyLabsOverlapHelper.KEY_BROWSER_DEV, Boolean.TRUE);
    GalaxyLabsOverlapHelper.OverlapReport rep463 = GalaxyLabsOverlapHelper.inspect(true, gl463Prefs, false, null);
    check("v4.6.3 Browser dev menu, Gallery Create Movie (STORYEDITOR=3), Weather PDE, overlap, backup & 33-arg RestartHelper/PendingRestartStore",
        !Config.D_BROWSER_DEV_MENU && !Config.D_GALLERY_CREATE_MOVIE && !Config.D_WEATHER_PDE
        && Config.isBrowserDevMenuTarget("com.sec.android.app.sbrowser")
        && !Config.isBrowserDevMenuTarget("com.sec.android.gallery3d")
        && Config.isWeatherPdeTarget("com.sec.android.daemonapp")
        && !Config.isWeatherPdeTarget("com.sec.android.app.shealth")
        && Integer.valueOf(3).equals(Config.resolveFloatingFeature(
            "getInt", Config.FF_GALLERY_STORYEDITOR, 20271, true, false, false, false, false,
            "com.sec.android.gallery3d", null, false, false, false, false, false, true))
        && "3".equals(Config.resolveFloatingFeature(
            "getString", Config.FF_GALLERY_STORYEDITOR, 20271, true, false, false, false, false,
            "com.sec.android.gallery3d", null, false, false, false, false, false, true))
        && Config.resolveFloatingFeature(
            "getInt", Config.FF_GALLERY_STORYEDITOR, 20271, true, false, false, false, false,
            "com.sec.android.gallery3d", null, false, false, false, false, false, false) == null
        && Config.resolveFloatingFeature(
            "getInt", Config.FF_GALLERY_STORYEDITOR, 20271, true, false, false, false, false,
            "com.sec.android.mimage.photoretouching", null, false, false, false, false, false, true) == null
        && !FloatingFeaturePatchHelper.SAFE_AI_TAGS.containsKey(Config.FF_GALLERY_STORYEDITOR)
        && rep463.overlapsKey(GalaxyLabsOverlapHelper.KEY_BROWSER_DEV)
        && Boolean.TRUE.equals(bk463Out.get(Config.K_BROWSER_DEV_MENU))
        && Boolean.TRUE.equals(bk463Out.get(Config.K_GALLERY_CREATE_MOVIE))
        && Boolean.TRUE.equals(bk463Out.get(Config.K_WEATHER_PDE))
        && plan463.packagesToForceStop.contains("com.sec.android.app.sbrowser")
        && plan463.packagesToForceStop.contains("com.sec.android.gallery3d")
        && plan463.packagesToForceStop.contains("com.sec.android.daemonapp")
        && deser463 != null && deser463.browserDevMenu && deser463.galleryCreateMovie && deser463.weatherPde);

    String browserBeta = "com.sec.android.app.sbrowser.beta";
    check("Samsung Internet Beta uses the browser preset and stays in AI-safe mode",
        Config.isBrowserDevMenuTarget(browserBeta) && Config.shouldSkipVersionSpoof(browserBeta)
        && Config.isMoreAiTarget(browserBeta) && !Config.isMoreAiTarget(browserBeta + ".fake")
        && "galaxy_ai_more".equals(Config.presetFor(browserBeta))
        && plan463.packagesToForceStop.contains(browserBeta)
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_FRAMEWORK_AI_BRIEF_FOR_UT,
               20271, true, false, false, false, false, browserBeta)));
    check("Beta is optional and has a version check independent of stable",
        CompatChecker.companionRequirements(s26uFull, "31.0.1.8").size() == compS26.size()+1
        && CompatChecker.buildScopeChecklist(java.util.Set.of(browserBeta), java.util.Set.of("galaxy_ai_more"),
               false, false, false, false, true, false, false, false, false, false, false)
             .stream().anyMatch(entry -> browserBeta.equals(entry.packageName) && entry.installed));

    check("Gallery stays in AI-safe mode without One UI 10 version spoofing",
        Config.shouldSkipVersionSpoof("com.sec.android.gallery3d")
        && Config.shouldSkipVersionSpoof("com.sec.android.gallery3d", 37)
        && Config.shouldSkipVersionSpoof("com.sec.android.mimage.photoretouching"));

    java.util.List<String> refreshPkgs = java.util.Arrays.asList(FloatingFeaturePatchHelper.REFRESH_PACKAGES);
    check("Live XML refresh includes Settings and detects Zygote pre-boot cache mismatch",
        refreshPkgs.contains("com.android.settings")
        && refreshPkgs.contains("com.samsung.android.settings.intelligence")
        && FloatingFeaturePatchHelper.needsRebootForZygoteCache(true, true, 0)
        && FloatingFeaturePatchHelper.needsRebootForZygoteCache(true, true, 20263)
        && !FloatingFeaturePatchHelper.needsRebootForZygoteCache(true, true, 20271)
        && !FloatingFeaturePatchHelper.needsRebootForZygoteCache(true, false, 0));

    CompatChecker.DeviceSnapshot s26uOneUi90BadEditor = new CompatChecker.DeviceSnapshot(
        37, 90000, 0, "6.3.50", "5.0.10.86", "1.0.00.60", false, "4.0.12.0",
        true, true, false, true, true,
        "5.9.50.10", "21.5.96.15", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "7.2.0.061", "4.0", "2.3", "1.0", "7.4.02.9", "1.0",
        null, 37, "17", true, true, true, "sep_basic", false, "1.0.00.75",
        "1.0", "1.0", "8.0", true, "panel");
    java.util.List<CompatChecker.DiagnosticTip> tips90 = CompatChecker.diagnoseIssues(
        s26uOneUi90BadEditor, true, false, true, false, false, pBase, false, false);
    boolean hasZygoteTip = tips90.stream().anyMatch(t -> "warn".equals(t.severity)
        && t.title.contains("waiting for boot preload"));
    boolean hasEditorTip = tips90.stream().anyMatch(t -> "warn".equals(t.severity)
        && t.title.contains("One UI 9.5 Photo Editor") && t.detail.contains("This image isn"));
    boolean noZygoteOrEditorOn95 = zoomOffTips.stream().noneMatch(t ->
        t.title.contains("waiting for boot preload") || t.title.contains("One UI 9.5 Photo Editor"));
    String recPe90 = null;
    String recPe95 = null;
    for (CompatChecker.CompanionRequirement cr : CompatChecker.companionRequirements(s26uOneUi90BadEditor)) {
      if ("com.sec.android.mimage.photoretouching".equals(cr.packageName)) recPe90 = cr.recommendedVersion;
    }
    for (CompatChecker.CompanionRequirement cr : CompatChecker.companionRequirements(s26uBeta3)) {
      if ("com.sec.android.mimage.photoretouching".equals(cr.packageName)) recPe95 = cr.recommendedVersion;
    }
    check("One UI 9.0 detects sideloaded 9.5 Photo Editor and Zygote cache mismatch without false positives on 9.5",
        CompatChecker.isOneUi95PhotoEditorOnOlderOneUi(s26uOneUi90BadEditor)
        && !CompatChecker.isOneUi95PhotoEditorOnOlderOneUi(s26uBeta3)
        && hasZygoteTip && hasEditorTip && noZygoteOrEditorOn95
        && recPe90 != null && recPe90.contains("3.9")
        && "4.0.12.0".equals(recPe95));

    check("gemini agent: opt-in Google app preset defaults off and skips version spoof",
        Boolean.FALSE.equals(Config.PRESET_DEFAULTS.get("gemini_agent"))
        && "gemini_agent".equals(Config.presetFor(Config.PKG_GOOGLE_APP))
        && Config.PRESETS.get("gemini_agent") != null
        && Config.PRESETS.get("gemini_agent").length == 1
        && Config.PKG_GOOGLE_APP.equals(Config.PRESETS.get("gemini_agent")[0])
        && Config.presetFor(Config.PKG_AGENT_UNDERSTANDER) == null
        && Config.isGeminiAgentTarget(Config.PKG_GOOGLE_APP)
        && !Config.isGeminiAgentTarget(Config.PKG_AGENT_UNDERSTANDER)
        && Config.shouldSkipVersionSpoof(Config.PKG_GOOGLE_APP)
        && Config.shouldSkipVersionSpoof(Config.PKG_GOOGLE_APP, 37)
        && Config.shouldSkipVersionSpoof(Config.PKG_AGENT_UNDERSTANDER)
        && Config.isAgentUnderstanderPackage(Config.PKG_AGENT_UNDERSTANDER)
        && Config.shouldSkipVersionSpoof("com.sec.android.gallery3d")
        && !Config.isBlocked(Config.PKG_GOOGLE_APP, null)
        && Config.isBlocked("com.samsung.android.samsungpass", null));
    check("gemini agent: stub detection, SDK 37.2 gate, and priv-app path",
        CompatChecker.isAgentUnderstanderStub("1.0.3.stub.arm64", false)
        && CompatChecker.isAgentUnderstanderStub("1.0.3", true)
        && !CompatChecker.isAgentUnderstanderStub("1.1.0", false)
        && !CompatChecker.isSdkAtLeast37_2(37, 0)
        && !CompatChecker.isSdkAtLeast37_2(37, 3700000)
        && CompatChecker.isSdkAtLeast37_2(37, 3700002)
        && CompatChecker.isSdkAtLeast37_2(37, 3700003)
        && CompatChecker.isPrivAppInstallPath("/product/priv-app/AgentUnderstander/AgentUnderstander.apk")
        && !CompatChecker.isPrivAppInstallPath("/data/app/~~x/com.google.android.apps.agentunderstander-1/base.apk"));
    CompatChecker.DeviceSnapshot stubSnap = new CompatChecker.DeviceSnapshot(
        37, 90500, 20263, "6.3.50", "5.0.10.86", "1.0", true, "3.9.10.15",
        true, false, false, true, true,
        "5.9.50.10", "21.5.91.33", "1.3.10.25", "3.0.02.16", "2.1.09.57",
        "6.30.0", "4.1.0", "2.3.10", "1.2.0", "7.4.02.1", "1.5.0",
        null, 37, "17", true, false, false,
        null, false, "1.0.00.75",
        null, null, null, false, "",
        null, null, null, null, null, null, null, null,
        java.util.Collections.emptyList(),
        3700000, "1.0.3.stub.arm64",
        "/product/priv-app/AgentUnderstander/AgentUnderstander.apk",
        true, "16.0.0", false);
    String stubText = CompatChecker.describeAgentUnderstander(stubSnap);
    java.util.Map<String, Boolean> geminiOn = new java.util.LinkedHashMap<>();
    geminiOn.put("gemini_agent", true);
    java.util.List<CompatChecker.DiagnosticTip> stubTips = CompatChecker.diagnoseIssues(
        stubSnap, true, false, false, false, false, geminiOn, false);
    boolean hasStubTip = false;
    for (CompatChecker.DiagnosticTip tip : stubTips) {
      if (tip.title.contains("stub-only") && tip.detail.contains("does not make the stub work")
          && tip.detail.contains("SDK 37.2")) hasStubTip = true;
    }
    java.util.Map<String, Object> autoGemini = CompatChecker.computeAutoSetupPrefs(stubSnap);
    java.util.List<CompatChecker.ScopeEntry> geminiScope = CompatChecker.buildScopeChecklist(
        java.util.Set.of(Config.PKG, Config.PKG_GOOGLE_APP),
        java.util.Set.of("gemini_agent"), false, false, false, false, false, false);
    boolean scopedGoogle = false, scopedUnderstander = false;
    for (CompatChecker.ScopeEntry se : geminiScope) {
      if (Config.PKG_GOOGLE_APP.equals(se.packageName)) scopedGoogle = true;
      if (Config.PKG_AGENT_UNDERSTANDER.equals(se.packageName)) scopedUnderstander = true;
    }
    check("gemini agent: diagnostics stay honest, auto-setup stays off, and scope never includes Understander",
        stubText.contains("stub-only")
        && !stubText.contains("/product/") && !stubText.contains("Path:")
        && stubText.contains("cannot run Gemini")
        && stubText.contains("Spoofing does not make the stub work")
        && stubText.contains("SDK 37.2")
        && stubText.contains("Google app 16.0.0")
        && hasStubTip
        && Boolean.FALSE.equals(autoGemini.get(Config.K_PRESET_PREFIX + "gemini_agent"))
        && scopedGoogle && !scopedUnderstander);

    check("headline lighting: default off and unknown presets fall back",
        "off".equals(Config.D_HEADLINE_LIGHTING_PRESET)
        && "headline_lighting_preset".equals(Config.K_HEADLINE_LIGHTING_PRESET)
        && "off".equals(Config.normalizeHeadlineLightingPreset(null))
        && "off".equals(Config.normalizeHeadlineLightingPreset("sparkle"))
        && "nudge".equals(Config.normalizeHeadlineLightingPreset("NUDGE"))
        && "nowbar".equals(Config.normalizeHeadlineLightingPreset("nowbar"))
        && "google_headline".equals(Config.normalizeHeadlineLightingPreset("google_headline"))
        && "guiding_light".equals(Config.normalizeHeadlineLightingPreset("guiding_light"))
        && "google_nudge".equals(Config.normalizeHeadlineLightingPreset("GOOGLE_NUDGE"))
        && Config.isHeadlineLightingPreset("off")
        && Config.isHeadlineLightingPreset("guiding_light")
        && !Config.isHeadlineLightingPreset("compose"));
    check("headline lighting: AiPresenceEffectView preset helpers and fallback gate",
        AiPresenceEffectView.parsePreset("off") == AiPresenceEffectView.Preset.OFF
        && AiPresenceEffectView.parsePreset("nudge") == AiPresenceEffectView.Preset.NUDGE
        && AiPresenceEffectView.parsePreset("nowbar") == AiPresenceEffectView.Preset.NOWBAR
        && AiPresenceEffectView.parsePreset("google_headline") == AiPresenceEffectView.Preset.GOOGLE_HEADLINE
        && AiPresenceEffectView.parsePreset("guiding_light") == AiPresenceEffectView.Preset.GUIDING_LIGHT
        && AiPresenceEffectView.parsePreset("google_nudge") == AiPresenceEffectView.Preset.GOOGLE_NUDGE
        && AiPresenceEffectView.durationMs(AiPresenceEffectView.Preset.NUDGE) == 4019L
        && AiPresenceEffectView.durationMs(AiPresenceEffectView.Preset.NOWBAR) == 4000L
        && AiPresenceEffectView.durationMs(AiPresenceEffectView.Preset.GOOGLE_HEADLINE) == 4000L
        && AiPresenceEffectView.durationMs(AiPresenceEffectView.Preset.GUIDING_LIGHT) == 4000L
        && AiPresenceEffectView.direction(AiPresenceEffectView.Preset.NUDGE) == -1
        && AiPresenceEffectView.direction(AiPresenceEffectView.Preset.NOWBAR) == 1
        && AiPresenceEffectView.shaderSupported(33)
        && !AiPresenceEffectView.shaderSupported(32)
        && AiPresenceEffectView.guidingLightNativeSdk(35)
        && !AiPresenceEffectView.guidingLightNativeSdk(34)
        && AiPresenceEffectView.usesShader(33, true)
        && !AiPresenceEffectView.usesShader(33, false)
        && !AiPresenceEffectView.usesShader(31, true)
        && AiPresenceEffectView.palette(AiPresenceEffectView.Preset.NUDGE, 0)[0] == 0xFF4DDBF0
        && AiPresenceEffectView.palette(AiPresenceEffectView.Preset.NOWBAR, 0)[0] == 0xFFFF4641
        && AiPresenceEffectView.palette(AiPresenceEffectView.Preset.GOOGLE_HEADLINE, 0xFF112233)[0] == 0xFF207CFF
        && AiPresenceEffectView.palette(AiPresenceEffectView.Preset.GOOGLE_NUDGE, 0)[0] == 0xFF4285F4
        && AiPresenceEffectView.cornerRadiusDp(AiPresenceEffectView.Preset.NUDGE) == 26f
        && AiPresenceEffectView.previewHeightDp(AiPresenceEffectView.Preset.NOWBAR) > AiPresenceEffectView.previewHeightDp(AiPresenceEffectView.Preset.NUDGE)
        && "Google Headline (approx.)".equals(AiPresenceEffectView.labelOf(AiPresenceEffectView.Preset.GOOGLE_HEADLINE))
        && "Guiding Light (in-app)".equals(AiPresenceEffectView.labelOf(AiPresenceEffectView.Preset.GUIDING_LIGHT))
        && "Google nudge glow (approx.)".equals(AiPresenceEffectView.labelOf(AiPresenceEffectView.Preset.GOOGLE_NUDGE)));
    check("headline gemini live: default off and works independently of optional Headline hook",
        !Config.D_HEADLINE_GEMINI_LIVE
        && "headline_gemini_live".equals(Config.K_HEADLINE_GEMINI_LIVE)
        && Config.shouldOverrideSysUiAiAgent(true, true)
        && !Config.shouldOverrideSysUiAiAgent(true, false)
        && Config.shouldOverrideSysUiAiAgent(false, true)
        && !Config.shouldOverrideSysUiAiAgent(false, false)
        && Boolean.TRUE.equals(Config.resolveHeadlineFloatingFeature(
            "getBoolean", Config.FF_COMMON_AI_AGENT, true, false, false, 20271, null, true))
        && "TRUE".equals(Config.resolveHeadlineFloatingFeature(
            "getString", Config.FF_COMMON_AI_AGENT, true, false, false, 20271, null, true))
        && Config.resolveHeadlineFloatingFeature(
            "getBoolean", Config.FF_COMMON_AI_AGENT, true, false, false, 20271, null, false) == null
        && Boolean.TRUE.equals(Config.resolveHeadlineFloatingFeature(
            "getBoolean", Config.FF_COMMON_AI_AGENT, false, false, false, 20271, null, true))
        && Integer.valueOf(20271).equals(Config.resolveHeadlineFloatingFeature(
            "getInt", Config.FF_AI_VERSION, false, false, false, 20271, null, true))
        && Config.resolveHeadlineFloatingFeature(
            "getInt", Config.FF_COMMON_AI_AGENT, true, false, false, 20271, null, true) == null
        && Boolean.TRUE.equals(SysUiReplyHooks.resolveSysUiFloatingFeatureArgs(
            "getBoolean", new Object[]{Config.FF_COMMON_AI_AGENT, Boolean.FALSE},
            true, false, false, 20271, Boolean.FALSE, true))
        && Boolean.TRUE.equals(SysUiReplyHooks.resolveSysUiFloatingFeatureArgs(
            "getBoolean", new Object[]{Config.FF_COMMON_AI_AGENT, Boolean.FALSE},
            false, false, false, 20271, Boolean.FALSE, true))
        && SysUiReplyHooks.resolveSysUiFloatingFeatureArgs(
            "getBoolean", new Object[]{Config.FF_COMMON_AI_AGENT},
            true, false, false, 20271, Boolean.FALSE, false) == null);
    check("headline gemini live: other packages keep their own AI agent resolution",
        Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, false, false, false, "com.android.systemui") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, false, false, false, "com.samsung.android.pac") == null
        && Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, false, false, false, Config.PKG_GOOGLE_APP) == null
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_COMMON_AI_AGENT, 20271, true, false, true, "com.samsung.android.honeyboard")));
    check("headline gemini live: notification match and readiness copy stay scoped",
        Config.isGeminiLiveHeadlineNotification(Config.PKG_GOOGLE_APP, 100, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveHeadlineNotification(Config.PKG_GOOGLE_APP, 101, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveHeadlineNotification(Config.PKG_GOOGLE_APP, 100, "other")
        && !Config.isGeminiLiveHeadlineNotification("com.samsung.android.pac", 100, Config.GEMINI_LIVE_CHANNEL_ID)
        && Config.describeGeminiLiveHeadlineReadiness(true, true, true, Boolean.TRUE).contains("gemini_agent")
        && Config.describeGeminiLiveHeadlineReadiness(true, true, true, Boolean.TRUE).contains("does not control the Headline pill")
        && Config.describeGeminiLiveHeadlineReadiness(false, true, false, null).contains("com.samsung.android.pac")
        && Config.describeGeminiLiveHeadlineReadiness(false, false, false, null).contains("is not requested")
        && Config.describeGeminiLiveHeadlineReadiness(true, true, true, Boolean.TRUE).contains("NOTI_ONGOING_GEMINI_DEMO"));
    check("headline gemini live: exceptional ongoing matcher, ZZLF NotiRune/BarRune, and RON agent constants",
        Config.shouldForceSysUiGeminiDemo(true, true)
        && Config.shouldForceSysUiGeminiDemo(false, true)
        && !Config.shouldForceSysUiGeminiDemo(true, false)
        && Config.shouldForceSysUiAgentEffects(true, false, false)
        && Config.shouldForceSysUiAgentEffects(false, true, false)
        && Config.shouldForceSysUiAgentEffects(false, false, true)
        && !Config.shouldForceSysUiAgentEffects(false, false, false)
        && "com.android.systemui.BarRune".equals(Config.SYSUI_BAR_RUNE)
        && "STATUS_BAR_HEADLINE".equals(Config.SYSUI_BAR_STATUS_BAR_HEADLINE)
        && "com.android.systemui.NotiRune".equals(Config.SYSUI_NOTI_RUNE)
        && "NOTI_ONGOING_GEMINI_DEMO".equals(Config.SYSUI_NOTI_ONGOING_GEMINI_DEMO)
        && "NOTI_ONGOING_ACTIVITY_20271_LOOK".equals(Config.SYSUI_NOTI_ONGOING_ACTIVITY_20271_LOOK)
        && "NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT".equals(Config.SYSUI_NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT)
        && "NOTI_ONGOING_ACTIVITY_AGENT_EFFECT".equals(Config.SYSUI_NOTI_ONGOING_ACTIVITY_AGENT_EFFECT)
        && "NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT".equals(Config.SYSUI_NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT)
        && "com.android.systemui.statusbar.notification.AllowedOngoingActivityListManager".equals(Config.SYSUI_ALLOWED_ONGOING_LIST_MGR)
        && "isRonAgentApp".equals(Config.SYSUI_IS_RON_AGENT_APP)
        && "com.android.systemui.headline.ui.viewmodel.HeadlineItemViewModel$HeadlineChipItemViewModel".equals(Config.SYSUI_HEADLINE_CHIP_VM)
        && "com.android.systemui.headline.ui.viewmodel.HeadlineEffect".equals(Config.SYSUI_HEADLINE_EFFECT)
        && "com.android.systemui.statusbar.phone.ongoingactivity.AgentAutomationEffect$GoogleShader".equals(Config.SYSUI_GOOGLE_SHADER)
        && Config.isGeminiRonAgentPackage(Config.PKG_GOOGLE_APP)
        && Config.isGeminiRonAgentPackage(Config.PKG_GEMINI_APP)
        && !Config.isGeminiRonAgentPackage("com.android.settings")
        && !Config.isGeminiRonAgentPackage("com.samsung.android.samsungpass")
        && Config.shouldForceSysUiBixbyAutomationEffect(true)
        && !Config.shouldForceSysUiBixbyAutomationEffect(false)
        && Boolean.FALSE.equals(Config.resolveHeadlineProp("getBoolean", Config.PROP_BLOCK_BIXBY_EFFECT, true))
        && "false".equals(Config.resolveHeadlineProp("get", Config.PROP_BLOCK_BIXBY_EFFECT, true))
        && "com.android.systemui.statusbar.phone.ongoingactivity.OngoingActivityDataHelper".equals(Config.SYSUI_ONGOING_ACTIVITY_DATA_HELPER)
        && "isExceptionalOngoingActivity".equals(Config.SYSUI_IS_EXCEPTIONAL_ONGOING_ACTIVITY)
        && Config.isGeminiLiveExceptionalOngoing(true, Config.PKG_GOOGLE_APP, 100, true, true, Config.GEMINI_LIVE_CHANNEL_ID)
        && Config.isGeminiLiveExceptionalOngoing(true, Config.PKG_GOOGLE_APP, 101, true, true, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveExceptionalOngoing(false, Config.PKG_GOOGLE_APP, 100, true, true, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveExceptionalOngoing(true, Config.PKG_GOOGLE_APP, 100, false, true, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveExceptionalOngoing(true, Config.PKG_GOOGLE_APP, 100, true, false, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveExceptionalOngoing(true, Config.PKG_GOOGLE_APP, 100, true, true, Config.GEMINI_MOBILE_CONTROL_CHANNEL_ID)
        && !Config.isGeminiLiveExceptionalOngoing(true, "com.samsung.android.pac", 100, true, true, Config.GEMINI_LIVE_CHANNEL_ID)
        && !SysUiReplyHooks.matchesGeminiLiveEntry(null));
    check("headline gemini live: mobile_control_channel_id stays a separate diagnostic",
        "mobile_control_channel_id".equals(Config.GEMINI_MOBILE_CONTROL_CHANNEL_ID)
        && Config.isGeminiMobileControlNotification(Config.PKG_GOOGLE_APP, Config.GEMINI_MOBILE_CONTROL_CHANNEL_ID)
        && !Config.isGeminiMobileControlNotification(Config.PKG_GOOGLE_APP, Config.GEMINI_LIVE_CHANNEL_ID)
        && !Config.isGeminiLiveHeadlineNotification(Config.PKG_GOOGLE_APP, 100, Config.GEMINI_MOBILE_CONTROL_CHANNEL_ID)
        && Config.describeGeminiMobileControlDiagnostic(true, Boolean.TRUE).contains("does not drive the Headline pill")
        && Config.describeGeminiMobileControlDiagnostic(false, null).contains("mobile_control_channel_id")
        && !Config.describeGeminiMobileControlDiagnostic(true, Boolean.FALSE).contains("id 100 on convmode_notification_channel_id was found"));
    java.util.Map<String, Object> lightingBk = new java.util.LinkedHashMap<>();
    lightingBk.put(Config.K_HEADLINE_LIGHTING_PRESET, "nowbar");
    lightingBk.put(Config.K_HEADLINE_GEMINI_LIVE, Boolean.TRUE);
    java.util.Map<String, Object> lightingOut = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(lightingBk));
    check("headline lighting and gemini live backup roundtrip",
        lightingOut != null
        && "nowbar".equals(lightingOut.get(Config.K_HEADLINE_LIGHTING_PRESET))
        && Boolean.TRUE.equals(lightingOut.get(Config.K_HEADLINE_GEMINI_LIVE))
        && SettingsBackupHelper.parseJson("{\"headline_lighting_preset\":\"sparkle\"}").get(Config.K_HEADLINE_LIGHTING_PRESET) == null
        && "guiding_light".equals(SettingsBackupHelper.parseJson("{\"headline_lighting_preset\":\"guiding_light\"}").get(Config.K_HEADLINE_LIGHTING_PRESET)));

    check("proactive assistance: three new toggles default off",
        "proactive_assistance_enabled".equals(Config.K_PROACTIVE_ASSISTANCE) && !Config.D_PROACTIVE_ASSISTANCE
        && "bixby_web_automation_unlock".equals(Config.K_BIXBY_WEB_AUTOMATION) && !Config.D_BIXBY_WEB_AUTOMATION
        && "pac_gemini_provider_unlock".equals(Config.K_PAC_GEMINI_PROVIDER) && !Config.D_PAC_GEMINI_PROVIDER);
    check("bixby browser bridge: defaults off, platform fallback and consent stay honest",
        !Config.D_BIXBY_BROWSER_BRIDGE && !Config.D_BIXBY_SDEVICE_PERMISSION
        && !Config.D_BIXBY_ONEUI_95000 && !Config.D_BIXBY_S27_MARKET
        && !Config.D_BIXBY_SBROWSER_CONSENT && !Config.D_BIXBY_WEB_AUTO_TRIGGER
        && "bixby_browser_bridge".equals(Config.K_BIXBY_BROWSER_BRIDGE)
        && BixbyBridgePolicy.isBixbyTarget("com.samsung.android.bixby.agent")
        && !BixbyBridgePolicy.isBixbyTarget("com.android.settings")
        && !BixbyBridgePolicy.isBixbyTarget("com.samsung.android.samsungpass")
        && BixbyBridgePolicy.shouldFallbackPlatform(null)
        && !BixbyBridgePolicy.shouldFallbackPlatform("platform")
        && BixbyBridgePolicy.isStubClassName("com.samsung.extensions.sdevicecontrol.Stub")
        && BixbyBridgePolicy.shouldSpoofSdevicePermission(true, true, BixbyBridgePolicy.PERM_SDEVICE)
        && !BixbyBridgePolicy.shouldSpoofSdevicePermission(true, false, BixbyBridgePolicy.PERM_SDEVICE)
        && !BixbyBridgePolicy.shouldSpoofSdevicePermission(false, true, BixbyBridgePolicy.PERM_SDEVICE)
        && BixbyBridgePolicy.shouldForceSdeviceAvailable(true, true)
        && !BixbyBridgePolicy.shouldForceSdeviceAvailable(true, false)
        && BixbyBridgePolicy.shouldSpoofOneUi95000(true, true)
        && !BixbyBridgePolicy.shouldSpoofOneUi95000(true, false)
        && BixbyBridgePolicy.shouldSpoofS27Market(true, true)
        && !BixbyBridgePolicy.shouldSpoofSbrowserConsent(true, false, BixbyBridgePolicy.SBROWSER)
        && BixbyBridgePolicy.shouldSpoofSbrowserConsent(true, true, BixbyBridgePolicy.SBROWSER)
        && !BixbyBridgePolicy.shouldSpoofSbrowserConsent(true, true, "com.android.settings")
        && BixbyBridgePolicy.shouldRegisterTrigger(true, true)
        && !BixbyBridgePolicy.shouldRegisterTrigger(true, false)
        && BixbyBridgePolicy.signatureArityMatches(5, 5)
        && !BixbyBridgePolicy.signatureArityMatches(4, 5)
        && BixbyBridgePolicy.ONEUI_95000 == 95000
        && "Galaxy S27 Ultra".equals(BixbyBridgePolicy.MARKET_S27)
        && "5.0.20.14".equals(BixbyBridgePolicy.TARGET_BIXBY_VERSION)
        && BixbyBridgePolicy.describeReadiness(true, "5.0.20.14", false, true).contains("platform sdevicecontrol library is present")
        && BixbyBridgePolicy.describeReadiness(true, "5.0.20.14", true, true).contains("consent stays unchanged")
        && BixbyBridgePolicy.isHardDeniedTarget("com.android.settings")
        && BixbyBridgePolicy.isHardDeniedTarget("com.samsung.android.samsungpass"));
    java.util.List<ProactiveSuggestionExtractor.Suggestion> routeHits =
        ProactiveSuggestionExtractor.extract("Sam", "Meet at the station, SW1A 1AA, need directions");
    java.util.List<ProactiveSuggestionExtractor.Suggestion> linkHits =
        ProactiveSuggestionExtractor.extract("Sam", "See https://example.com/path for details");
    java.util.List<ProactiveSuggestionExtractor.Suggestion> unsafeHits =
        ProactiveSuggestionExtractor.extract("Sam", "Open javascript:alert(1) and intent://scan and file:///sdcard/x");
    java.util.List<ProactiveSuggestionExtractor.Suggestion> eventHits =
        ProactiveSuggestionExtractor.extract("Sam", "Meeting tomorrow at 15:30");
    java.util.List<ProactiveSuggestionExtractor.Suggestion> reminderHits =
        ProactiveSuggestionExtractor.extract("Sam", "Remind me tomorrow morning");
    check("proactive extractor: Plan route, Review link, Add event, Add reminder",
        routeHits.stream().anyMatch(s -> ProactiveSuggestionExtractor.LABEL_PLAN_ROUTE.equals(s.label))
        && linkHits.stream().anyMatch(s -> ProactiveSuggestionExtractor.LABEL_REVIEW_LINK.equals(s.label)
            && "https://example.com/path".equals(s.payload))
        && unsafeHits.stream().noneMatch(s -> ProactiveSuggestionExtractor.LABEL_REVIEW_LINK.equals(s.label))
        && !ProactiveSuggestionExtractor.isSafeHttpUrl("javascript:alert(1)")
        && !ProactiveSuggestionExtractor.isSafeHttpUrl("intent://scan")
        && !ProactiveSuggestionExtractor.isSafeHttpUrl("file:///sdcard/x")
        && eventHits.stream().anyMatch(s -> ProactiveSuggestionExtractor.LABEL_ADD_EVENT.equals(s.label))
        && reminderHits.stream().anyMatch(s -> ProactiveSuggestionExtractor.LABEL_ADD_REMINDER.equals(s.label)));
    check("proactive denylist blocks banking, Wallet, Pass, Settings and Store",
        ProactiveSuggestionExtractor.isHardDenied("com.android.settings")
        && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.settings")
        && ProactiveSuggestionExtractor.isHardDenied("com.sec.android.app.samsungapps")
        && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.wallet")
        && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.spay")
        && ProactiveSuggestionExtractor.isHardDenied("com.samsung.android.samsungpass")
        && ProactiveSuggestionExtractor.isHardDenied("com.barclays.android.barclaysmobilebanking")
        && ProactiveSuggestionExtractor.isHardDenied("com.paypal.android.p2pmobile")
        && !ProactiveSuggestionExtractor.isHardDenied("com.whatsapp")
        && !ProactiveSuggestionExtractor.isAllowedPackage("com.samsung.android.wallet",
            java.util.Collections.singleton("com.samsung.android.wallet"))
        && ProactiveSuggestionExtractor.isAllowedPackage("com.whatsapp",
            ProactiveSuggestionExtractor.defaultAllowlist()));
    check("proactive helpers: empty nudge actions, geo uri, Bixby allowed mode, PAC Google names, AI lift scope",
        ProactiveSuggestionExtractor.nudgeActionsEmpty(null)
        && ProactiveSuggestionExtractor.nudgeActionsEmpty(java.util.Collections.emptyList())
        && !ProactiveSuggestionExtractor.nudgeActionsEmpty(java.util.Collections.singletonList("x"))
        && ProactiveSuggestionExtractor.geoUri("SW1A 1AA").startsWith("geo:0,0?q=")
        && "allowed".equals(ProactiveSuggestionExtractor.allowedWebAutomationMode())
        && ProactiveSuggestionExtractor.isGooglePacProvider("GOOGLE")
        && ProactiveSuggestionExtractor.isGooglePacProvider("GOOGLE_OPENAI")
        && !ProactiveSuggestionExtractor.isGooglePacProvider("SCS_AI")
        && ProactiveSuggestionExtractor.apiVersionAtLeast("8", 8)
        && !ProactiveSuggestionExtractor.apiVersionAtLeast("7", 8)
        && SmartSuggestionsAiLift.shouldLift("com.samsung.android.smartsuggestions", true, false)
        && SmartSuggestionsAiLift.shouldLift("com.samsung.android.smartsuggestions", false, true)
        && !SmartSuggestionsAiLift.shouldLift("com.sec.android.gallery3d", true, true)
        && !SmartSuggestionsAiLift.shouldLift("com.android.settings", true, true)
        && Integer.valueOf(20271).equals(SmartSuggestionsAiLift.resolveAiVersion(
            "getInt", Config.FF_AI_VERSION, Integer.valueOf(20263), 20271))
        && Config.shouldSkipVersionSpoof("com.sec.android.gallery3d"));
    java.util.Map<String, Object> proactiveBk = new java.util.LinkedHashMap<>();
    proactiveBk.put(Config.K_PROACTIVE_ASSISTANCE, Boolean.TRUE);
    proactiveBk.put(Config.K_BIXBY_WEB_AUTOMATION, Boolean.TRUE);
    proactiveBk.put(Config.K_BIXBY_BROWSER_BRIDGE, Boolean.TRUE);
    proactiveBk.put(Config.K_BIXBY_SDEVICE_PERMISSION, Boolean.TRUE);
    proactiveBk.put(Config.K_PAC_GEMINI_PROVIDER, Boolean.TRUE);
    java.util.Map<String, Object> proactiveOut = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(proactiveBk));
    check("proactive backup roundtrip keeps the three opt-in toggles",
        proactiveOut != null
        && Boolean.TRUE.equals(proactiveOut.get(Config.K_PROACTIVE_ASSISTANCE))
        && Boolean.TRUE.equals(proactiveOut.get(Config.K_BIXBY_WEB_AUTOMATION))
        && Boolean.TRUE.equals(proactiveOut.get(Config.K_BIXBY_BROWSER_BRIDGE))
        && Boolean.TRUE.equals(proactiveOut.get(Config.K_BIXBY_SDEVICE_PERMISSION))
        && Boolean.TRUE.equals(proactiveOut.get(Config.K_PAC_GEMINI_PROVIDER)));
    check("gemini fallback: defaults off, model sanitising, payload parse and HTTP errors",
        !GeminiAuthStore.defaultFallbackEnabled()
        && !GeminiAuthStore.isConsentAndFallbackEnabled(true, false)
        && GeminiAuthStore.isConsentAndFallbackEnabled(true, true)
        && "gemini-2.5-flash".equals(GeminiAuthStore.DEFAULT_MODEL)
        && "gemini-2.5-flash".equals(GeminiAuthStore.normalizeModel("../escape"))
        && "gemini-2.5-pro".equals(GeminiAuthStore.normalizeModel("gemini-2.5-pro"))
        && GeminiFallbackClient.endpoint("gemini-2.5-flash").endsWith("gemini-2.5-flash:generateContent")
        && GeminiFallbackClient.missingKeyMessage().contains("never ships a key")
        && GeminiFallbackClient.classifyHttp(401).contains("API key")
        && GeminiFallbackClient.classifyHttp(429).contains("usage limit")
        && GeminiFallbackClient.buildPayload("sys", "hi").contains("systemInstruction")
        && "OK".equals(GeminiFallbackClient.extractText("{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"omit\"},{\"text\":\"OK\"}]}}]}"))
        && GeminiFallbackClient.extractText("{\"error\":{\"message\":\"nope\"}}").isEmpty()
        && GeminiFallbackClient.redactSensitive("key AIzaSyDummyKeyValue123").contains("AIza***")
        && !GeminiFallbackClient.redactSensitive("key AIzaSyDummyKeyValue123").contains("DummyKey"));
    check("gemini fallback: AiRouter summaries and missing-key copy",
        AiRouter.describeRoute(true, false, true, true, "gemini-2.5-flash", false, null)
            .contains("Gemini (gemini-2.5-flash) fallback")
        && AiRouter.describeRoute(false, false, true, true, "gemini-2.5-flash", true, "gpt-5.4-mini")
            .contains("Gemini (gemini-2.5-flash) then ChatGPT")
        && AiRouter.describeRoute(false, false, true, false, null, false, null)
            .equals("Instant rules active")
        && AiRouter.missingCloudKeyMessage(true, false, false, false).contains("Gemini API key")
        && AiRouter.missingCloudKeyMessage(false, false, false, false).contains("Gemini or ChatGPT"));
    check("gus nudge test: defaults off, type sanitising, self-test key and inject guards",
        !Config.D_SYSUI_NUDGE_GUS_TEST
        && "sysui_nudge_gus_test".equals(Config.K_SYSUI_NUDGE_GUS_TEST)
        && "nudge_action_gus".equals(Config.D_SYSUI_NUDGE_GUS_TYPE)
        && "nudge_recall_gus".equals(Config.normalizeGusNudgeType("NUDGE_RECALL_GUS"))
        && "nudge_action_gus".equals(Config.normalizeGusNudgeType("other"))
        && SysUiPayload.isGusNudgeType("nudge_action_gus")
        && SysUiPayload.isGusSelfTestKey("0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631")
        && !SysUiPayload.validKey("0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631")
        && SysUiPayload.isGusSelfTestNotification(Config.PKG, 4815, "gus_nudge_test")
        && SysUiPayload.shouldInjectGusNudges(true, "0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631", true, false, Config.PKG)
        && !SysUiPayload.shouldInjectGusNudges(false, "0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631", true, false, Config.PKG)
        && !SysUiPayload.shouldInjectGusNudges(true, "0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631", false, false, Config.PKG)
        && !SysUiPayload.shouldInjectGusNudges(true, "0|uk.localresearch.oneuimodule2|4815|gus_nudge_test|10631", true, true, Config.PKG)
        && !SysUiPayload.shouldInjectGusNudges(true, "0|com.whatsapp|1|tag|10517", true, false, "com.whatsapp")
        && !SysUiPayload.shouldInjectGusNudges(true, "0|com.openai.chatgpt|4415|null|10497", true, false, "com.openai.chatgpt")
        && !SysUiPayload.shouldInjectGusNudges(true, "0|com.android.settings|1|tag|1000", true, false, "com.android.settings")
        && !SysUiPayload.shouldInjectGusNudges(true, "0|com.samsung.android.samsungpass|1|tag|1000", true, false, "com.samsung.android.samsungpass")
        && "Reply".equals(SysUiPayload.gusChipLabel("nudge_action_gus"))
        && "Recall".equals(SysUiPayload.gusChipLabel("nudge_recall_gus")));
    java.util.Map<String, Object> gusBk = new java.util.LinkedHashMap<>();
    gusBk.put(Config.K_SYSUI_NUDGE_GUS_TEST, Boolean.TRUE);
    gusBk.put(Config.K_SYSUI_NUDGE_GUS_TYPE, "nudge_recall_gus");
    java.util.Map<String, Object> gusOut = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(gusBk));
    check("gus nudge backup roundtrip and unknown type rejected",
        gusOut != null
        && Boolean.TRUE.equals(gusOut.get(Config.K_SYSUI_NUDGE_GUS_TEST))
        && "nudge_recall_gus".equals(gusOut.get(Config.K_SYSUI_NUDGE_GUS_TYPE))
        && SettingsBackupHelper.parseJson("{\"sysui_nudge_gus_type\":\"sparkle\"}").get(Config.K_SYSUI_NUDGE_GUS_TYPE) == null);
    check("pac gemini readiness copy stays honest",
        Config.describePacGeminiReadiness(false, null, "20271", true).contains("not installed")
        && Config.describePacGeminiReadiness(true, "1.0.00.75", "20263", false).contains("needs AI_VERSION 20271")
        && Config.describePacGeminiReadiness(true, "1.0.00.75", "20271", true).contains("SCS_AI can migrate")
        && Config.describePacGeminiReadiness(true, "1.0.00.80", "20271", true).contains("signatures do not match")
        && Config.describePacGeminiReadiness(true, "1.0.00.75", "20271", true).contains("stores no PAC key")
        && Config.describePacGeminiReadiness(true, "1.0.00.75", "20271", true).contains("not been verified"));
    try {
        javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        org.w3c.dom.Document faDoc = factory.newDocumentBuilder()
            .parse(new java.io.File("app/res/values-fa/strings.xml"));
        org.w3c.dom.Document enDoc = factory.newDocumentBuilder()
            .parse(new java.io.File("app/res/values/strings.xml"));
        check("values-fa/strings.xml is well-formed XML", faDoc.getDocumentElement() != null
            && "resources".equals(faDoc.getDocumentElement().getTagName()));
        java.util.Set<String> enNames = new java.util.HashSet<>();
        java.util.Set<String> faNames = new java.util.HashSet<>();
        org.w3c.dom.NodeList enNodes = enDoc.getElementsByTagName("string");
        org.w3c.dom.NodeList faNodes = faDoc.getElementsByTagName("string");
        for (int i = 0; i < enNodes.getLength(); i++) {
            enNames.add(((org.w3c.dom.Element) enNodes.item(i)).getAttribute("name"));
        }
        boolean placeholdersOk = true;
        for (int i = 0; i < faNodes.getLength(); i++) {
            org.w3c.dom.Element el = (org.w3c.dom.Element) faNodes.item(i);
            faNames.add(el.getAttribute("name"));
        }
        for (String name : enNames) {
            if (!faNames.contains(name)) placeholdersOk = false;
        }
        check("values-fa/strings.xml keeps every English strings.xml name", placeholdersOk && faNames.containsAll(enNames));
        String faXml = java.nio.file.Files.readString(java.nio.file.Path.of("app/res/values-fa/strings.xml"));
        String enXml = java.nio.file.Files.readString(java.nio.file.Path.of("app/res/values/strings.xml"));
        check("values-fa/strings.xml preserves format specifiers from strings.xml",
            countToken(enXml, "%s") == countToken(faXml, "%s")
            && countToken(enXml, "%d") == countToken(faXml, "%d")
            && countToken(enXml, "%1$s") == countToken(faXml, "%1$s")
            && faXml.contains("OneUi Pro"));
        String faAll = "";
        java.nio.file.Path faDir = java.nio.file.Path.of("app/res/values-fa");
        if (java.nio.file.Files.isDirectory(faDir)) {
            try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.list(faDir)) {
                for (java.nio.file.Path pth : walk.collect(java.util.stream.Collectors.toList())) {
                    if (pth.toString().endsWith(".xml")) faAll += java.nio.file.Files.readString(pth);
                }
            }
        }
    String roundJson = java.nio.file.Files.readString(java.nio.file.Path.of("app/src/full/assets/agsl_now_bar_roundrect.json"));
    String squirJson = java.nio.file.Files.readString(java.nio.file.Path.of("app/src/full/assets/agsl_now_bar_squircle.json"));
    String roundPass1 = NowBarShaderSource.pass1Agsl(roundJson);
    String squirPass1 = NowBarShaderSource.pass1Agsl(squirJson);
    String roundCanvas = NowBarShaderSource.pass1CanvasAgsl(roundJson);
    check("now bar & headline glow: defaults stay off and SysUi early-return gate covers all features",
        !Config.D_NOW_BAR_AGSL_GLOW
        && "now_bar_agsl_glow".equals(Config.K_NOW_BAR_AGSL_GLOW)
        && !Config.D_NOW_BAR_AGSL_SQUIRCLE
        && Config.D_NOW_BAR_AGSL_BLUR
        && "now_bar_agsl_squircle".equals(Config.K_NOW_BAR_AGSL_SQUIRCLE)
        && "now_bar_agsl_blur".equals(Config.K_NOW_BAR_AGSL_BLUR)
        && !Config.D_HEADLINE_AGSL_GLOW
        && "headline_agsl_glow".equals(Config.K_HEADLINE_AGSL_GLOW)
        && !Config.D_HEADLINE_AGSL_SQUIRCLE
        && Config.D_HEADLINE_AGSL_BLUR
        && "headline_agsl_squircle".equals(Config.K_HEADLINE_AGSL_SQUIRCLE)
        && "headline_agsl_blur".equals(Config.K_HEADLINE_AGSL_BLUR)
        && !Config.D_HEADLINE_GOOGLE_ENERGY
        && "headline_google_energy".equals(Config.K_HEADLINE_GOOGLE_ENERGY)
        && !Config.anySysUiFeatureEnabled(false, false, false, false, false, false, false, false, false, false)
        && Config.anySysUiFeatureEnabled(false, false, false, false, false, false, true, false, false, false)
        && Config.anySysUiFeatureEnabled(false, false, false, false, false, false, false, false, true, false)
        && Config.anySysUiFeatureEnabled(false, false, false, false, false, false, false, false, false, true));
    check("now bar glow: extracted roundrect and squircle shaders stay intact and read Pass 2 0.015 uniform radius",
        NowBarShaderSource.looksLikeRoundRect(roundPass1)
        && NowBarShaderSource.looksLikeSquircle(squirPass1)
        && NowBarGlowMath.hasComposableUniform(roundPass1)
        && NowBarGlowMath.hasComposableUniform(squirPass1)
        && roundPass1.contains("#FF8D7A")
        && squirPass1.contains("uSquirclePower")
        && NowBarShaderSource.pass1Uniforms(roundJson) != null
        && NowBarShaderSource.pass1Uniforms(roundJson).length() >= 20
        && NowBarShaderSource.pass2IsBlur(roundJson)
        && Math.abs(NowBarShaderSource.pass2UniformRadiusX(roundJson) - 0.015f) < 0.0001f
        && Math.abs(NowBarShaderSource.pass2UniformRadiusY(squirJson) - 0.015f) < 0.0001f
        && Math.abs(NowBarShaderSource.pass2RadiusX(roundJson) - 0.015f) < 0.0001f
        && Math.abs(NowBarShaderSource.pass2RadiusY(squirJson) - 0.015f) < 0.0001f
        && Math.abs(NowBarShaderSource.pass2OuterRadiusX(roundJson) - 0.09f) < 0.0001f
        && NowBarShaderSource.pass2AgslSafe(roundJson, 0f, 0f).isEmpty()
        && NowBarShaderSource.pass2AgslSafe(roundJson, 0.015f, 0f).isEmpty()
        && NowBarShaderSource.pass2AgslSafe(roundJson, Float.NaN, 0.015f).isEmpty()
        && !NowBarShaderSource.pass2AgslSafe(roundJson, 0.015f, 0.015f).isEmpty()
        && NowBarShaderSource.frameRate(roundJson) == 60);
    check("now bar glow: canvas shader strips unused composable uniform with whitespace tolerance",
        !NowBarGlowMath.hasComposableUniform(roundCanvas)
        && roundCanvas.contains("getRoundedRectPoint")
        && !NowBarGlowMath.hasComposableUniform(NowBarShaderSource.pass1CanvasAgsl(squirJson))
        && NowBarGlowMath.stripComposableUniform("uniform shader composable;\nvec4 main(){}").equals("\nvec4 main(){}")
        && NowBarGlowMath.stripComposableUniform("uniform  shader\tcomposable ;\nvec4 main(){}").equals("\nvec4 main(){}")
        && NowBarGlowMath.hasComposableUniform("uniform   shader   composable;"));
    check("now bar & headline glow: crisp feathered blur tuning, zero/NaN bypass, and pill uniforms",
        NowBarGlowMath.overlayWidth(1000f, 24f) == 1048f
        && NowBarGlowMath.overlayHeight(160f, 24f) == 208f
        && NowBarGlowMath.normSize(160f, 208f) > 0.76f && NowBarGlowMath.normSize(160f, 208f) < 0.78f
        && Math.abs(NowBarGlowMath.cornerRadius(NowBarGlowMath.normSize(160f, 208f)) - 0.3846f) < 0.002f
        && NowBarGlowMath.cornerRadius(1.2f) == 0.5f
        && NowBarGlowMath.cornerRadius(0.04f) == 0.05f
        && NowBarGlowMath.headlineRectDim(84f, 7f) == 70f
        && NowBarGlowMath.headlineCornerRadius(42f, 84f, 0.84f) <= 0.42f
        && NowBarGlowMath.headlineCornerRadius(42f, 84f, 0.84f) >= 0.05f
        && !NowBarGlowMath.canCompilePass2Agsl(0f, 0f)
        && !NowBarGlowMath.canCompilePass2Agsl(0.015f, 0f)
        && !NowBarGlowMath.canCompilePass2Agsl(Float.NaN, 0.015f)
        && !NowBarGlowMath.canCompilePass2Agsl(Float.POSITIVE_INFINITY, 0.015f)
        && NowBarGlowMath.canCompilePass2Agsl(0.015f, 0.015f)
        && NowBarGlowMath.shouldApplyBlur(true, 0.015f, 0.015f)
        && !NowBarGlowMath.shouldApplyBlur(false, 0.015f, 0.015f)
        && !NowBarGlowMath.shouldApplyBlur(true, 0f, 0f)
        && !NowBarGlowMath.shouldApplyBlur(true, 0.015f, 0f)
        && !NowBarGlowMath.shouldApplyBlur(true, Float.NaN, 0.015f)
        && !NowBarGlowMath.shouldApplyBlur(true, Float.POSITIVE_INFINITY, 0.015f)
        && NowBarGlowMath.shouldApplyBlurPx(true, 7.5f, 7.5f)
        && !NowBarGlowMath.shouldApplyBlurPx(true, 0.4f, 0.4f)
        && !NowBarGlowMath.shouldApplyBlurPx(true, 0f, 0f)
        && Math.abs(NowBarGlowMath.blurPx(0.015f) - 7.5f) < 0.001f
        && NowBarGlowMath.blurPx(0.09f) <= NowBarGlowMath.MAX_NOW_BAR_BLUR_PX
        && NowBarGlowMath.blurPx(0.09f) < 20f
        && NowBarGlowMath.blurPx(0f) == 0f
        && NowBarGlowMath.nowBarBlurPx(0.015f, 3.5f) >= 7.5f
        && NowBarGlowMath.nowBarBlurPx(0.015f, 3.5f) <= NowBarGlowMath.MAX_NOW_BAR_BLUR_PX
        && NowBarGlowMath.headlineBlurPx(0.015f, 3.5f) >= 2f
        && NowBarGlowMath.headlineBlurPx(0.015f, 3.5f) <= NowBarGlowMath.MAX_HEADLINE_BLUR_PX
        && NowBarGlowMath.headlineBlurPx(0f, 3.5f) == 0f);
    check("now bar & headline glow: dt phase integration, Reduce Motion, pause gates, and effect precedence",
        Math.abs(NowBarGlowMath.advanceTimeSec(1.0f, 1_000_000_000L, 1_016_666_667L) - 1.0166667f) < 0.001f
        && NowBarGlowMath.advanceTimeSec(2.5f, 1_000_000_000L, 5_000_000_000L) == 2.5f
        && NowBarGlowMath.advanceTimeSec(2.5f, 0L, 1_000_000_000L) == 2.5f
        && NowBarGlowMath.shouldAnimate(true, false, true, true, false, true, true, true, false, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, true, false, true, true, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(false, false, true, true, false, true, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(true, true, true, true, false, true, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, false, false, true, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, true, true, true, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, true, false, false, true, true, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, true, false, true, true, false, 37)
        && !NowBarGlowMath.shouldAnimate(true, false, true, true, false, true, true, true, 32)
        && NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, true, false, true, false, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, false, true, false, true, false, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, false, false, true, false, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, true, true, true, false, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, true, false, false, false, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, true, false, true, true, 37)
        && !NowBarGlowMath.shouldAnimateHeadline(true, false, true, true, true, false, true, false, 32)
        && NowBarGlowMath.chooseHeadlineEffectMode(true, false, true, true, NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.KEEP_EXISTING
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.MUSIC_AGSL
        && NowBarGlowMath.chooseHeadlineEffectMode(false, true, false, false, NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.GOOGLE_ENERGY
        && NowBarGlowMath.chooseHeadlineEffectMode(false, false, false, false, NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.MEDIA) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.CALL) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.OTHER) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(false, true, false, true, NowBarGlowMath.HeadlineChipKind.BIXBY_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.BIXBY_AI_AGENT) == NowBarGlowMath.HeadlineEffectMode.MUSIC_AGSL
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.HeadlineChipKind.OTHER_AI_AUTOMATION) == NowBarGlowMath.HeadlineEffectMode.MUSIC_AGSL
        && NowBarGlowMath.shaderSupported(33)
        && !NowBarGlowMath.shaderSupported(32)
        && NowBarGlowMath.NOW_BAR_ROOT_ID == 0x7e0a0943);
    java.util.Map<String, Object> glowBk = new java.util.LinkedHashMap<>();
    glowBk.put(Config.K_NOW_BAR_AGSL_GLOW, Boolean.TRUE);
    glowBk.put(Config.K_NOW_BAR_AGSL_SQUIRCLE, Boolean.TRUE);
    glowBk.put(Config.K_NOW_BAR_AGSL_BLUR, Boolean.FALSE);
    glowBk.put(Config.K_HEADLINE_AGSL_GLOW, Boolean.TRUE);
    glowBk.put(Config.K_HEADLINE_AGSL_SQUIRCLE, Boolean.TRUE);
    glowBk.put(Config.K_HEADLINE_AGSL_BLUR, Boolean.FALSE);
    glowBk.put(Config.K_HEADLINE_GOOGLE_ENERGY, Boolean.TRUE);
    java.util.Map<String, Object> glowOut = SettingsBackupHelper.parseJson(SettingsBackupHelper.exportJson(glowBk));
    check("now bar & headline glow backup roundtrip and search indexing",
        glowOut != null
        && Boolean.TRUE.equals(glowOut.get(Config.K_NOW_BAR_AGSL_GLOW))
        && Boolean.TRUE.equals(glowOut.get(Config.K_NOW_BAR_AGSL_SQUIRCLE))
        && Boolean.FALSE.equals(glowOut.get(Config.K_NOW_BAR_AGSL_BLUR))
        && Boolean.TRUE.equals(glowOut.get(Config.K_HEADLINE_AGSL_GLOW))
        && Boolean.TRUE.equals(glowOut.get(Config.K_HEADLINE_AGSL_SQUIRCLE))
        && Boolean.FALSE.equals(glowOut.get(Config.K_HEADLINE_AGSL_BLUR))
        && Boolean.TRUE.equals(glowOut.get(Config.K_HEADLINE_GOOGLE_ENERGY))
        && !FeatureSearch.find("headline pill agsl", false, java.util.Collections.emptyMap()).isEmpty()
        && !FeatureSearch.find("google energy headline", false, java.util.Collections.emptyMap()).isEmpty());
    String sysUiHooksSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/SysUiReplyHooks.java"));
    String nowBarHooksSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/NowBarGlowHooks.java"));
    int setupHeadlineStart = sysUiHooksSrc.indexOf("private static void setupHeadline(");
    int setupNotiRuneStart = sysUiHooksSrc.indexOf("private static void setupNotiRuneFlags(");
    int hasBoundStart = sysUiHooksSrc.indexOf("static boolean hasBoundSystemUiApplication()");
    int applyNotiRuneStart = sysUiHooksSrc.indexOf("private static void applyNotiRuneFlags(");
    int matchesGeminiStart = sysUiHooksSrc.indexOf("static boolean matchesGeminiLiveEntry(");
    String setupHeadlineBody = (setupHeadlineStart > 0 && setupNotiRuneStart > setupHeadlineStart)
        ? sysUiHooksSrc.substring(setupHeadlineStart, setupNotiRuneStart) : "";
    String setupNotiRuneBody = (setupNotiRuneStart > 0 && hasBoundStart > setupNotiRuneStart)
        ? sysUiHooksSrc.substring(setupNotiRuneStart, hasBoundStart) : "";
    String applyNotiRuneBody = (applyNotiRuneStart > 0 && matchesGeminiStart > applyNotiRuneStart)
        ? sysUiHooksSrc.substring(applyNotiRuneStart, matchesGeminiStart) : "";
    int primeBasicRunePos = applyNotiRuneBody.indexOf("Class.forName(Config.SYSUI_BASIC_RUNE, true, cl)");
    int barRunePos = applyNotiRuneBody.indexOf("Config.SYSUI_BAR_RUNE");
    int notiRunePos = applyNotiRuneBody.indexOf("Config.SYSUI_NOTI_RUNE");
    check("sysui startup clinit guard: defer *Rune after SystemUIInitializer.init, prime BasicRune first, never force presence mutex",
        !Config.canTouchSystemUiRunes(false)
        && Config.canTouchSystemUiRunes(true)
        && "com.android.systemui.BasicRune".equals(Config.SYSUI_BASIC_RUNE)
        && "com.android.systemui.SystemUIInitializer".equals(Config.SYSUI_INITIALIZER)
        && "com.android.systemui.application.impl.SystemUIApplicationImpl".equals(Config.SYSUI_APPLICATION_IMPL)
        && !SysUiReplyHooks.hasBoundSystemUiApplication()
        && !SysUiReplyHooks.applyDeferredRuneFlags(null, true, true, true, "jvm-test")
        && !setupHeadlineBody.isEmpty()
        && !setupHeadlineBody.contains("SYSUI_BAR_RUNE")
        && !setupHeadlineBody.contains("SYSUI_NOTI_RUNE")
        && !setupHeadlineBody.contains("applyNotiRuneFlags(")
        && !setupNotiRuneBody.isEmpty()
        && !setupNotiRuneBody.contains("applyNotiRuneFlags(")
        && !setupNotiRuneBody.contains("beforeHookedMethod")
        && setupNotiRuneBody.contains("afterHookedMethod")
        && setupNotiRuneBody.contains("Config.SYSUI_INITIALIZER")
        && setupNotiRuneBody.contains("Config.SYSUI_APPLICATION_IMPL")
        && setupNotiRuneBody.contains("callApplicationOnCreate")
        && applyNotiRuneBody.contains("Config.canTouchSystemUiRunes(hasBoundSystemUiApplication())")
        && primeBasicRunePos > 0
        && barRunePos > primeBasicRunePos
        && notiRunePos > primeBasicRunePos
        && !applyNotiRuneBody.contains("setStaticBooleanIfNeeded(\n                        rune, Config.SYSUI_NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT")
        && !applyNotiRuneBody.contains("setStaticBooleanIfNeeded(rune, Config.SYSUI_NOTI_ONGOING_ACTIVITY_AUTOMATION_USING_PRESENCE_EFFECT")
        && !applyNotiRuneBody.contains("setStaticBooleanField")
        && !nowBarHooksSrc.contains("NotiRune")
        && !nowBarHooksSrc.contains("BarRune")
        && !nowBarHooksSrc.contains("BasicRune")
        && !nowBarHooksSrc.contains("LsRune"));
    int gusHooksStart = sysUiHooksSrc.indexOf("private static void installGusNudgeTestHooks(");
    int nudgeColorsStart = sysUiHooksSrc.indexOf("private static void installNudgeGoogleColorsHook(");
    int phishingStart = sysUiHooksSrc.indexOf("private static boolean phishingRanking(");
    String gusHooksBody = (gusHooksStart > 0 && nudgeColorsStart > gusHooksStart)
        ? sysUiHooksSrc.substring(gusHooksStart, nudgeColorsStart) : "";
    String nudgeColorsBody = (nudgeColorsStart > 0 && phishingStart > nudgeColorsStart)
        ? sysUiHooksSrc.substring(nudgeColorsStart, phishingStart) : "";
    check("proactive assistance gemini colors: NudgeEnergyEffectView hook, getTextNudges Action fix, and 8-stop GoogleColors palette",
        "com.android.systemui.statusbar.policy.NudgeEnergyEffectView".equals(Config.SYSUI_NUDGE_ENERGY_VIEW)
        && Config.shouldForceNudgeGoogleColors(true, false)
        && Config.shouldForceNudgeGoogleColors(false, true)
        && !Config.shouldForceNudgeGoogleColors(false, false)
        && Config.gusInjectsActionNudges("nudge_action_gus")
        && !Config.gusInjectsTextNudges("nudge_action_gus")
        && !Config.gusInjectsActionNudges("nudge_recall_gus")
        && Config.gusInjectsTextNudges("nudge_recall_gus")
        && ProactiveSysUiChips.chipGlowPreset(true, false) == AiPresenceEffectView.Preset.GOOGLE_NUDGE
        && ProactiveSysUiChips.chipGlowPreset(false, true) == AiPresenceEffectView.Preset.GOOGLE_NUDGE
        && ProactiveSysUiChips.chipGlowPreset(false, false) == AiPresenceEffectView.Preset.NUDGE
        && AiPresenceEffectView.GOOGLE_NUDGE_PALETTE.length == 8
        && AiPresenceEffectView.GOOGLE_NUDGE_PALETTE[0] == 0xFF4285F4
        && AiPresenceEffectView.GOOGLE_NUDGE_PALETTE[1] == 0xFF9378FF
        && AiPresenceEffectView.GOOGLE_NUDGE_PALETTE[7] == 0xFF00A99B
        && !gusHooksBody.isEmpty()
        && !gusHooksBody.contains("ArrayList<CharSequence>")
        && gusHooksBody.contains("buildGusActions(ranking, type)")
        && nudgeColorsBody.contains("Config.SYSUI_NUDGE_ENERGY_VIEW")
        && nudgeColorsBody.contains("\"configure\"")
        && nudgeColorsBody.contains("\"gus\""));
    check("v4.8.18 proactive codec: STATE_PROACTIVE, kind whitelist/aliases, unsafe-scheme rejection, dedupe, and bounds",
        SysUiPayload.validState(SysUiPayload.STATE_PROACTIVE)
        && "proactive".equals(SysUiPayload.STATE_PROACTIVE)
        && "route".equals(SysUiPayload.normalizeProactiveKind("navigate"))
        && "route".equals(SysUiPayload.normalizeProactiveKind("route"))
        && "link".equals(SysUiPayload.normalizeProactiveKind("view_url"))
        && "link".equals(SysUiPayload.normalizeProactiveKind("link"))
        && "event".equals(SysUiPayload.normalizeProactiveKind("calendar"))
        && "event".equals(SysUiPayload.normalizeProactiveKind("event"))
        && "reminder".equals(SysUiPayload.normalizeProactiveKind("reminder"))
        && "copy".equals(SysUiPayload.normalizeProactiveKind("copy"))
        && "dial".equals(SysUiPayload.normalizeProactiveKind("dial"))
        && SysUiPayload.normalizeProactiveKind("share") == null
        && SysUiPayload.normalizeProactiveKind("exec") == null
        && SysUiPayload.normalizeProactiveKind("") == null
        && SysUiPayload.hasUnsafeScheme("javascript:alert(1)")
        && SysUiPayload.hasUnsafeScheme("file:///etc/passwd")
        && SysUiPayload.hasUnsafeScheme("content://sms/1")
        && SysUiPayload.hasUnsafeScheme("data:text/html,<b>x</b>")
        && SysUiPayload.hasUnsafeScheme("intent:#Intent;end")
        && !SysUiPayload.hasUnsafeScheme("https://example.org/path")
        && "https://example.org/a".equals(SysUiPayload.cleanProactivePayload("link", "https://example.org/a"))
        && SysUiPayload.cleanProactivePayload("link", "javascript:alert(1)") == null
        && SysUiPayload.cleanProactivePayload("link", "file:///tmp/a") == null
        && SysUiPayload.cleanProactivePayload("link", "content://media/1") == null
        && SysUiPayload.cleanProactivePayload("link", "data:text/plain,hi") == null
        && SysUiPayload.cleanProactivePayload("link", "intent://x") == null
        && "+44 7700 900123".equals(SysUiPayload.cleanProactivePayload("dial", " +44 7700 900123 "))
        && "(020) 7946-0000".equals(SysUiPayload.cleanProactivePayload("dial", "(020) 7946-0000"))
        && SysUiPayload.cleanProactivePayload("dial", "12") == null
        && SysUiPayload.cleanProactivePayload("dial", "---") == null
        && SysUiPayload.cleanProactivePayload("dial", "07700900123abc") == null
        && SysUiPayload.cleanProactivePayload("dial", "1234567890123456789012345") == null
        && SysUiPayload.cleanProactivePayload("route", "a".repeat(181)) == null
        && SysUiPayload.cleanProactivePayload("route", "14 Market Street, Leeds LS1 6DT") != null
        && "Dentist\nTomorrow 09:00".equals(SysUiPayload.cleanProactivePayload("event", "Dentist\r\nTomorrow 09:00"))
        && SysUiPayload.cleanProactivePayload("copy", "javascript:void(0)") == null
        && "482913".equals(SysUiPayload.cleanProactivePayload("copy", " 482913 ")));
    java.util.List<SysUiPayload.ProactiveChip> cleanedChips = SysUiPayload.cleanProactiveChips(
        new String[]{"navigate", "route", "view_url", "calendar", "dial", "copy", "unknown", "link"},
        new String[]{" Plan\nRoute ", "plan route", "Open menu", "Dentist 09:00", "Call Sam", "x".repeat(41), "Bad", "Bad url"},
        new String[]{"14 Market St, LS1 6DT", "14 Market St, LS1 6DT", "https://example.org/menu", "Dentist\nTomorrow 09:00", "+44 7700 900123", "123456", "foo", "javascript:alert(1)"});
    check("v4.8.18 cleanProactiveChips caps at 3, single-line trims, dedupes case-insensitively, drops bad items",
        cleanedChips.size() == 3
        && "route".equals(cleanedChips.get(0).kind) && "Plan Route".equals(cleanedChips.get(0).label)
        && "link".equals(cleanedChips.get(1).kind) && "Open menu".equals(cleanedChips.get(1).label)
        && "event".equals(cleanedChips.get(2).kind) && "Dentist 09:00".equals(cleanedChips.get(2).label));
    String linkSrc = "Check out the menu at https://cafe.example.org/menu and meet at 14 Market Street, Leeds LS1 6DT";
    java.util.List<Suggestion> gemLinks = GemmaRuntime.parse(
        "{\"suggestions\":[{\"type\":\"link\",\"label\":\"Open menu\",\"payload\":\"https://cafe.example.org/menu\"},{\"type\":\"route\",\"label\":\"Route to cafe\",\"payload\":\"14 Market Street, Leeds LS1 6DT\"}]}",
        "com.whatsapp", linkSrc);
    java.util.List<SysUiPayload.ProactiveChip> fromGem = SysUiPayload.fromSuggestions(gemLinks);
    check("v4.8.18 GemmaRuntime parses link/route and maps cleanly to ProactiveChips while rejecting unsafe URLs",
        GemmaRuntime.SYSTEM_PROMPT.contains("link")
        && gemLinks != null && gemLinks.size() == 2
        && fromGem.size() == 2
        && "link".equals(fromGem.get(0).kind) && "Open menu".equals(fromGem.get(0).label)
        && "route".equals(fromGem.get(1).kind) && "Route to cafe".equals(fromGem.get(1).label)
        && GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"link\",\"label\":\"Bad\",\"payload\":\"javascript:alert(1)\"}]}", "com.whatsapp", "javascript:alert(1)").isEmpty()
        && GemmaRuntime.parse("{\"suggestions\":[{\"type\":\"link\",\"label\":\"Halluc\",\"payload\":\"https://evil.example/x\"}]}", "com.whatsapp", linkSrc).isEmpty());
    check("v4.8.18 proactive hard-deny enforced on keys",
        SysUiPayload.shouldServeProactiveKey("0|com.whatsapp|1|tag|10517")
        && !SysUiPayload.shouldServeProactiveKey("0|com.android.settings|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|com.sec.android.app.samsungapps|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|com.samsung.android.wallet|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|com.samsung.android.samsungpass|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|com.monzo.android|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|uk.localresearch.oneuimodule2|1|tag|1000")
        && !SysUiPayload.shouldServeProactiveKey("0|com.frankonedigital.featuresunlocker|1|tag|1000"));
    SysUiPayload.ProactiveDedupeCache dedupe = new SysUiPayload.ProactiveDedupeCache();
    String kWa = "0|com.whatsapp|7|chat|10517";
    boolean d1 = dedupe.shouldProcess(kWa, "Sam", "Meet at 3pm");
    boolean d2 = dedupe.shouldProcess(kWa, "Sam", "Meet at   3pm ");
    boolean d3 = dedupe.shouldProcess(kWa, "Sam", "Meet at 4pm");
    dedupe.forget(kWa);
    boolean d4 = dedupe.shouldProcess(kWa, "Sam", "Meet at 4pm");
    for (int di = 0; di < 80; di++) dedupe.shouldProcess("0|com.whatsapp|" + di + "|t|10517", "Sam", "Msg " + di);
    check("v4.8.18 ProactiveDedupeCache deduplicates identical updates, detects edits, forgets, and bounds size",
        d1 && !d2 && d3 && d4
        && SysUiPayload.proactiveContentHash(kWa, "Sam", "Hi").equals(SysUiPayload.proactiveContentHash(kWa, "Sam", "Hi"))
        && !SysUiPayload.proactiveContentHash(kWa, "Sam", "Hi").equals(SysUiPayload.proactiveContentHash(kWa, "Sam", "Bye"))
        && dedupe.size() <= SysUiPayload.MAX_PROACTIVE_DEDUPE_ENTRIES);
    SysUiReplyHooks.MAP.clear();
    SysUiReplyHooks.PROACTIVE_MAP.clear();
    long pNow = System.currentTimeMillis();
    String replyKey = "0|com.whatsapp|99|r|10517";
    SysUiReplyHooks.putBounded(replyKey, new SysUiReplyHooks.St(SysUiPayload.NUDGE_READY, java.util.Collections.singletonList("On my way"), pNow + 60_000L), pNow);
    for (int pi = 0; pi < 30; pi++) {
        SysUiReplyHooks.putBoundedProactive("0|com.whatsapp|" + pi + "|p|10517",
            new SysUiReplyHooks.ProactiveSt(cleanedChips, pNow + 60_000L + pi * 100L), pNow);
    }
    SysUiReplyHooks.putBoundedProactive("0|com.samsung.android.samsungpass|1|t|1000",
        new SysUiReplyHooks.ProactiveSt(cleanedChips, pNow + 60_000L), pNow);
    SysUiReplyHooks.putBoundedProactive(replyKey,
        new SysUiReplyHooks.ProactiveSt(cleanedChips, pNow + 60_000L), pNow);
    boolean isolatedBeforeClear = SysUiReplyHooks.live(replyKey) != null
        && SysUiReplyHooks.liveProactive(replyKey) != null
        && SysUiReplyHooks.PROACTIVE_MAP.size() == SysUiReplyHooks.MAX_MAP_ENTRIES
        && SysUiReplyHooks.liveProactive("0|com.samsung.android.samsungpass|1|t|1000") == null;
    SysUiReplyHooks.clearKey(replyKey, pNow);
    boolean clearedBoth = SysUiReplyHooks.live(replyKey) == null && SysUiReplyHooks.liveProactive(replyKey) == null;
    SysUiReplyHooks.MAP.clear();
    SysUiReplyHooks.PROACTIVE_MAP.clear();
    check("v4.8.18 PROACTIVE_MAP is bounded to 24, hard-deny filtered, isolated from MAP, and cleared together",
        isolatedBeforeClear && clearedBoth);
    String proactiveChipsSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/ProactiveSysUiChips.java"));
    String playBridgeSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/play/java/uk/localresearch/oneuimodule2/SysUiBridge.java"));
    String fullBridgeSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/SysUiBridge.java"));
    String listenerSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/SuggestionsListenerService.java"));
    check("v4.8.18 System UI security isolation: zero keys/network in SysUi hooks, private copy receiver, Play zero-hook",
        !sysUiHooksSrc.contains("GeminiAuthStore")
        && !sysUiHooksSrc.contains("GeminiFallbackClient")
        && !sysUiHooksSrc.contains("HttpURLConnection")
        && !sysUiHooksSrc.contains("generativelanguage.googleapis.com")
        && !proactiveChipsSrc.contains("GeminiAuthStore")
        && !proactiveChipsSrc.contains("GeminiFallbackClient")
        && !proactiveChipsSrc.contains("HttpURLConnection")
        && sysUiHooksSrc.contains("RECEIVER_NOT_EXPORTED")
        && sysUiHooksSrc.contains("COPY_TOKEN")
        && sysUiHooksSrc.contains("SysUiPayload.GUS_ACTION")
        && sysUiHooksSrc.contains("liveProactive(key)")
        && proactiveChipsSrc.contains("SysUiReplyHooks.liveProactive(")
        && fullBridgeSrc.contains("EXTRA_PROACTIVE_KINDS")
        && fullBridgeSrc.contains("pushProactive(")
        && playBridgeSrc.contains("pushProactive(")
        && playBridgeSrc.contains("proactiveEnabled(")
        && !playBridgeSrc.contains("sendBroadcast")
        && !playBridgeSrc.contains("com.android.systemui")
        && listenerSrc.contains("PROACTIVE_DEDUPE")
        && listenerSrc.contains("ProactiveSuggestionExtractor.isHardDenied")
        && listenerSrc.contains("SysUiBridge.pushProactive("));
    float[] relPill = NowBarGlowMath.accumulateRelativeRect(
        848f, 224f,
        new float[]{0f, 0f, 0f, 0f, 296f, 0f},
        new float[]{0f, 0f, 0f, 0f, 0f, 0f},
        new float[]{1f, 1f, 1f, 1f, 1f, 1f},
        new float[]{1f, 1f, 1f, 1f, 1f, 1f},
        new float[]{424f, 424f, 424f, 424f, 424f, 720f},
        new float[]{112f, 112f, 112f, 112f, 166.5f, 166.5f});
    check("v4.8.18 Now Bar nested pill ranking, relative offset accumulation, fullscreen/square rejection, and Display.STATE_ON AoD pause",
        NowBarGlowMath.isDisplayAwake(2)
        && !NowBarGlowMath.isDisplayAwake(0)
        && !NowBarGlowMath.isDisplayAwake(1)
        && !NowBarGlowMath.isDisplayAwake(3)
        && !NowBarGlowMath.isDisplayAwake(4)
        && NowBarGlowMath.pillCandidatePriority("nowbar_cardview_background", "androidx.cardview.widget.CardView", 848f, 224f, 1440f, 333f, 3.75f)
            > NowBarGlowMath.pillCandidatePriority("NowBarMediaCardView", "com.android.systemui.facewidget.plugin.NowBarMediaCardView", 848f, 224f, 1440f, 333f, 3.75f)
        && NowBarGlowMath.pillCandidatePriority("NowBarMediaCardView", "com.android.systemui.facewidget.plugin.NowBarMediaCardView", 848f, 224f, 1440f, 333f, 3.75f)
            > NowBarGlowMath.pillCandidatePriority("card_stack_container", "com.android.systemui.facewidget.plugin.NowBarCardStackView", 848f, 224f, 1440f, 333f, 3.75f)
        && NowBarGlowMath.pillCandidatePriority("card_stack_container", "com.android.systemui.facewidget.plugin.NowBarCardStackView", 848f, 224f, 1440f, 333f, 3.75f)
            > NowBarGlowMath.pillCandidatePriority("nowbar_card_container", "android.widget.FrameLayout", 848f, 224f, 1440f, 333f, 3.75f)
        && NowBarGlowMath.pillCandidatePriority("now_bar_parent_container", "android.widget.FrameLayout", 848f, 333f, 1440f, 333f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("", "android.widget.FrameLayout", 1440f, 333f, 1440f, 333f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("background_shader_parent", "android.widget.FrameLayout", 848f, 848f, 1440f, 333f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("media_lighting", "com.android.systemui.MediaLightingView", 848f, 848f, 1440f, 333f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("fullscreen_now_bar_container", "android.widget.FrameLayout", 1440f, 3120f, 1440f, 3120f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("expanded_now_bar_click_panel", "android.view.View", 1440f, 3120f, 1440f, 3120f, 3.75f) == 0
        && NowBarGlowMath.pillCandidatePriority("", "android.widget.FrameLayout", 1440f, 3120f, 1440f, 3120f, 3.75f) == 0
        && Math.abs(relPill[0] - 296f) < 0.01f
        && Math.abs(relPill[1] - 0f) < 0.01f
        && Math.abs(relPill[2] - 848f) < 0.01f
        && Math.abs(relPill[3] - 224f) < 0.01f
        && Math.abs(NowBarGlowMath.overlayWidth(relPill[2], 90f) - 1028f) < 0.01f
        && Math.abs(NowBarGlowMath.overlayHeight(relPill[3], 90f) - 404f) < 0.01f
        && nowBarHooksSrc.contains("StatusBarStateControllerImpl")
        && nowBarHooksSrc.contains("setIsDozing")
        && nowBarHooksSrc.contains("hookAllMethods(npvc, \"setDozing\"")
        && nowBarHooksSrc.contains("DisplayManager")
        && nowBarHooksSrc.contains("isDisplayStateOn")
        && nowBarHooksSrc.contains("pillCandidatePriority")
        && nowBarHooksSrc.contains("measurePillInHost"));
    check("v4.8.18 Headline pill glow uses overContents=false behind contents with tight 24dp rim math",
        Math.abs(NowBarGlowMath.HEADLINE_INSET_DP - 1.5f) < 0.001f
        && Math.abs(NowBarGlowMath.HEADLINE_THICKNESS - 0.038f) < 0.001f
        && Math.abs(NowBarGlowMath.MAX_HEADLINE_BLUR_PX - 3.5f) < 0.001f
        && NowBarGlowMath.headlineBlurPx(0.015f, 3.75f) >= 2.5f
        && NowBarGlowMath.headlineBlurPx(0.015f, 3.75f) <= 3.5f
        && nowBarHooksSrc.contains("ctor.newInstance(Boolean.FALSE, effectKey, playFn, stopFn, createViewFn)"));
    java.util.List<Suggestion> replySugs = SysUiPayload.repliesToSuggestions(
        "com.instagram.android",
        java.util.Arrays.asList("Sounds great, see you around 7!", "On my way", "Yes definitely still on for tonight, can't wait to catch up with everyone!"));
    java.util.List<Suggestion> mergedWithAction = SysUiPayload.mergeProactiveActionsAndReplies(gemLinks, replySugs);
    java.util.List<SysUiPayload.ProactiveChip> mergedChips = SysUiPayload.fromSuggestions(mergedWithAction);
    check("v4.8.18 Gemini reply chips: kind=reply, sparkle_vec icon (zero ic_dialog_info), RemoteInput receiver, and smart-reply dedupe",
        "reply".equals(SysUiPayload.normalizeProactiveKind("reply"))
        && "On my way".equals(SysUiPayload.cleanProactivePayload("reply", " On my way "))
        && SysUiPayload.cleanProactivePayload("reply", "javascript:alert(1)") == null
        && SysUiPayload.cleanProactivePayload("reply", "x".repeat(141)) == null
        && ProactiveSuggestionExtractor.defaultAllowlist().contains("com.instagram.android")
        && replySugs.size() == 3
        && "On my way".equals(replySugs.get(0).actionLabel)
        && mergedChips.size() == 3
        && SysUiPayload.hasReplyChip(mergedChips)
        && mergedChips.get(2).kind.equals(SysUiPayload.KIND_REPLY)
        && mergedChips.get(2).label.length() <= SysUiPayload.MAX_PROACTIVE_LABEL_LEN
        && !sysUiHooksSrc.contains("android.R.drawable.ic_dialog_info")
        && sysUiHooksSrc.contains("\"sparkle_vec\"")
        && sysUiHooksSrc.contains("ACTION_SYSUI_REPLY")
        && sysUiHooksSrc.contains("sendDirectReplyOrCopy")
        && sysUiHooksSrc.contains("SysUiPayload.hasReplyChip(")
        && listenerSrc.contains("pushProactiveForMessage("));
    String headlineFragSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/HeadlineSubFragment.java"));
    check("v4.8.19 stock-faithful Headline scoping: Media/Call/Timer/Sports ALWAYS NONE, AI agents only, zero headlineAccentWeight hook, and test toggle label",
        NowBarGlowMath.classifyHeadlineChip("media", "com.sec.android.app.music", true) == NowBarGlowMath.HeadlineChipKind.MEDIA
        && NowBarGlowMath.classifyHeadlineChip("media", "", false) == NowBarGlowMath.HeadlineChipKind.MEDIA
        && NowBarGlowMath.classifyHeadlineChip("callChip-1", "com.samsung.android.incallui", false) == NowBarGlowMath.HeadlineChipKind.CALL
        && NowBarGlowMath.classifyHeadlineChip("notif:com.sec.android.app.clockpackage", "com.sec.android.app.clockpackage", false) == NowBarGlowMath.HeadlineChipKind.OTHER
        && NowBarGlowMath.classifyHeadlineChip("notif:com.espn.score_center", "com.espn.score_center", false) == NowBarGlowMath.HeadlineChipKind.OTHER
        && NowBarGlowMath.classifyHeadlineChip("notif:com.google.android.googlequicksearchbox", "com.google.android.googlequicksearchbox", false) == NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT
        && NowBarGlowMath.classifyHeadlineChip("notif:123", "com.google.android.apps.bard", false) == NowBarGlowMath.HeadlineChipKind.GOOGLE_AI_AGENT
        && NowBarGlowMath.classifyHeadlineChip("notif:com.samsung.android.bixby.agent", "com.samsung.android.bixby.agent", false) == NowBarGlowMath.HeadlineChipKind.BIXBY_AI_AGENT
        && NowBarGlowMath.classifyHeadlineChip("notif:ai_automation", "com.example.auto", false) == NowBarGlowMath.HeadlineChipKind.OTHER_AI_AUTOMATION
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.classifyHeadlineChip("media", "com.sec.android.app.music", true)) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(false, true, false, true, NowBarGlowMath.classifyHeadlineChip("media", "com.spotify.music", true)) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.classifyHeadlineChip("callChip-99", "com.samsung.android.incallui", false)) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(true, true, false, true, NowBarGlowMath.classifyHeadlineChip("notif:com.sec.android.app.clockpackage", "com.sec.android.app.clockpackage", false)) == NowBarGlowMath.HeadlineEffectMode.NONE
        && NowBarGlowMath.chooseHeadlineEffectMode(false, true, false, true, NowBarGlowMath.classifyHeadlineChip("notif:com.google.android.googlequicksearchbox", "com.google.android.googlequicksearchbox", false)) == NowBarGlowMath.HeadlineEffectMode.GOOGLE_ENERGY
        && NowBarGlowMath.chooseHeadlineEffectMode(true, false, false, true, NowBarGlowMath.classifyHeadlineChip("notif:com.google.android.googlequicksearchbox", "com.google.android.googlequicksearchbox", false)) == NowBarGlowMath.HeadlineEffectMode.MUSIC_AGSL
        && Math.abs(NowBarGlowMath.HEADLINE_OUTER_PAD_DP - 3.8f) < 0.001f
        && Math.abs(NowBarGlowMath.HEADLINE_OUTER_THICKNESS - 0.042f) < 0.001f
        && Math.abs(NowBarGlowMath.MIN_HEADLINE_OUTER_BLUR_PX - 3.0f) < 0.001f
        && Math.abs(NowBarGlowMath.MAX_HEADLINE_OUTER_BLUR_PX - 5.5f) < 0.001f
        && Math.abs(NowBarGlowMath.headlineOuterBlurPx(0.015f, 3.75f) - 4.5f) < 0.01f
        && NowBarGlowMath.headlineOuterBlurPx(0f, 3.75f) == 0f
        && NowBarGlowMath.overlayHeight(120f, 3.8f * 3.75f) <= 149f
        && !nowBarHooksSrc.contains("headlineAccentWeight")
        && !nowBarHooksSrc.contains("SecHeadlineAccentStrokeKt")
        && nowBarHooksSrc.contains("classifyHeadlineChip")
        && nowBarHooksSrc.contains("HeadlineOuterGlowOverlayView")
        && nowBarHooksSrc.contains("findHeadlineOuterHost")
        && nowBarHooksSrc.contains("detachFromHost()")
        && nowBarHooksSrc.contains("getLocationInWindow(")
        && nowBarHooksSrc.contains("LinearLayout")
        && headlineFragSrc.contains("\"Headline pill AGSL glow (test)\""));
    String fullBtnProviderSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/InAppButtonGlowProvider.java"));
    String playBtnProviderSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/play/java/uk/localresearch/oneuimodule2/InAppButtonGlowProvider.java"));
    String glowFrameSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/AiGlowButtonFrame.java"));
    check("v4.8.19 in-app glowing buttons: K_EDGE_GLOW/Reduce-Motion/Battery-Saver gating, Ask Gemini blue/cyan/lavender aura, and Play isolation",
        AiGlowButtonFrame.shouldAnimateGlow(true, true, true, true, true, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(false, true, true, true, true, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, false, true, true, true, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, true, false, true, true, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, true, true, false, true, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, true, true, true, false, false, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, true, true, true, true, true, false)
        && !AiGlowButtonFrame.shouldAnimateGlow(true, true, true, true, true, false, true)
        && AiGlowButtonFrame.shouldShowGlow(true, true, true)
        && !AiGlowButtonFrame.shouldShowGlow(false, true, true)
        && AiGlowButtonFrame.GEMINI_AURA_PALETTE.length == 6
        && AiGlowButtonFrame.GEMINI_AURA_PALETTE[0] == 0xFF4285F4
        && AiGlowButtonFrame.GEMINI_AURA_PALETTE[2] == 0xFF4DDBF0
        && AiGlowButtonFrame.GEMINI_AURA_PALETTE[4] == 0xFF9378FF
        && AiGlowButtonFrame.geminiBlurPx(3.75f) >= 8f && AiGlowButtonFrame.geminiBlurPx(3.75f) <= 13f
        && InAppButtonGlowProvider.usesSamsungMusicAsset()
        && fullBtnProviderSrc.contains("NowBarShaderSource.pass1CanvasAgsl")
        && fullBtnProviderSrc.contains("NowBarGlowMath.hasComposableUniform")
        && fullBtnProviderSrc.contains("RenderEffect.createBlurEffect")
        && glowFrameSrc.contains("Config.K_EDGE_GLOW")
        && glowFrameSrc.contains("isPowerSaveMode")
        && playBtnProviderSrc.contains("return false;")
        && !playBtnProviderSrc.contains("NowBar")
        && !playBtnProviderSrc.contains("agsl_now_bar")
        && !playBtnProviderSrc.contains("xposed"));
    String proactiveFragSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/ProactiveAssistanceFragment.java"));
    String bixbyBridgeSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/BixbyBrowserBridgeHooks.java"));
    String bixbyWebSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/BixbyWebAutomationHooks.java"));
    String configSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/Config.java"));
    String featureHubCheckSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/FeatureHubFragments.java"));
    check("v4.8.23 floating Proactive popup completely deleted while GUS self-test lock and in-notification chips stay intact",
        !java.nio.file.Files.exists(
            java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/ProactivePopupController.java"))
        && !sysUiHooksSrc.contains("ProactivePopupController")
        && !sysUiHooksSrc.contains("proactive_floating_popup")
        && !sysUiHooksSrc.contains("EXTRA_PROACTIVE_POPUP")
        && !fullBridgeSrc.contains("EXTRA_PROACTIVE_POPUP")
        && !fullBridgeSrc.contains("pushProactivePopupTest")
        && !fullBridgeSrc.contains("proactivePopupEnabled")
        && !proactiveFragSrc.contains("proactive_floating_popup")
        && !proactiveFragSrc.contains("Test proactive popup")
        && !featureHubCheckSrc.contains("proactive_floating_popup")
        && !featureHubCheckSrc.contains("Test proactive popup")
        && !configSrc.contains("proactive_floating_popup")
        && FeatureSearch.find("floating proactive popup", false, java.util.Collections.emptyMap()).isEmpty()
        && FeatureSearch.find("test proactive popup", false, java.util.Collections.emptyMap()).isEmpty()
        && sysUiHooksSrc.contains("ACTION_SYSUI_GUS_TEST_ACK")
        && sysUiHooksSrc.contains("GUS glow self-test OK")
        && !sysUiHooksSrc.contains("CATEGORY_HOME")
        && !sysUiHooksSrc.contains("dummyIntent("));
    check("v4.8.20 Bixby 5.0.20.14 bridge targets, SBrowser API_VERSION key, updateTaskAutomationMode, and SmartSuggestions NOW_NUDGE_VERSION lift",
        "com.samsung.android.sbrowser.automation.API_VERSION".equals(ProactiveAssistanceFragment.SBROWSER_API_VERSION_META_KEY)
        && proactiveFragSrc.contains("SBROWSER_API_VERSION_META_KEY")
        && bixbyBridgeSrc.contains("com.samsung.android.libraries.sdevicecontrol.SDeviceControlCompat")
        && bixbyBridgeSrc.contains("com.samsung.android.libraries.sdevicecontrol.SDeviceControlExtensions")
        && bixbyBridgeSrc.contains("com.samsung.android.agentcore.sdk.automation.AutomationAgentSdk$Companion")
        && bixbyBridgeSrc.contains("com.samsung.android.bixby.agent.vendor.sec.n")
        && bixbyBridgeSrc.contains("com.samsung.android.bixby.agent.vendor.sec.e")
        && bixbyBridgeSrc.contains("com.samsung.android.agentcore.sdk.automation.AutomationAgentSdk")
        && bixbyBridgeSrc.contains("com.samsung.android.libraries.sdevicecontrol.extensions.impl.SDeviceControlExtensionsImpl")
        && bixbyBridgeSrc.contains("isSDeviceControlAutomationConsentAllowed")
        && bixbyBridgeSrc.contains("getConsentStateForTarget")
        && bixbyBridgeSrc.contains("\"modelBrandName\"")
        && !bixbyBridgeSrc.contains("\"marketName\"")
        && bixbyWebSrc.contains("\"updateTaskAutomationMode\"")
        && bixbyWebSrc.contains("\"setTaskAutomationMode\"")
        && Integer.valueOf(3).equals(SmartSuggestionsAiLift.resolveAiVersion(
            "getInt", Config.FF_FRAMEWORK_NOW_NUDGE, Integer.valueOf(1), 20271))
        && "3".equals(SmartSuggestionsAiLift.resolveAiVersion(
            "getString", Config.FF_FRAMEWORK_NOW_NUDGE, "2", 20271))
        && Integer.valueOf(4).equals(SmartSuggestionsAiLift.resolveAiVersion(
            "getInt", Config.FF_FRAMEWORK_NOW_NUDGE, Integer.valueOf(4), 20271)));
    String appsFragSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/AppsFragment.java"));
    String fullDownloadsSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/FullToolsSubFragments.java"));
    String fullBridgeUiSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/FlavorUiBridge.java"));
    String featureHubSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/java/uk/localresearch/oneuimodule2/FeatureHubFragments.java"));
    String bottomNavXml = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/res/menu/menu_bottom_nav.xml"));
    String toolbarMenuXml = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/full/res/menu/menu_settings_toolbar.xml"));
    String playBridgeCheckSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/play/java/uk/localresearch/oneuimodule2/FlavorUiBridge.java"));
    String navLabels = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/res/values/strings_navigation.xml"));
    HomeUiState.Snapshot firstRun = HomeUiState.resolve(true, true, false, true, false, 0, false);
    check("First run cannot show both Setup required and Setup complete",
        firstRun.mode == HomeUiState.Mode.SETUP_REQUIRED
        && !firstRun.setupReady() && !firstRun.shouldCollapseChecklist(false));
    check("Pending restarts keep the checklist open and unverified",
        !HomeUiState.resolve(true, true, false, true, true, 1, false).shouldCollapseChecklist(false)
        && !HomeUiState.resolve(true, true, false, true, true, 0, true).setupReady());
    check("v4.8.21 3-tab Full navigation (Home, Features, Settings), minimal toolbar, auto-collapsing checklist, 9 app groups, 4-category Download Hub, and 5-row Settings",
        HolidayTitle.expandedTitleSp(true, 412, false) == 44f
        && HolidayTitle.expandedTitleSp(true, 320, false) == 36f
        && HolidayTitle.expandedTitleSp(true, 800, true) == 36f
        && HolidayTitle.expandedTitleSp(false, 412, false) == 32f
        && HomeUiState.resolve(true, true, false, true, true, 0, false).shouldCollapseChecklist(false)
        && !HomeUiState.resolve(true, true, false, true, true, 0, false).shouldCollapseChecklist(true)
        && !HomeUiState.resolve(false, true, false, true, true, 0, false).shouldCollapseChecklist(false)
        && !HomeUiState.resolve(true, true, false, false, true, 0, false).shouldCollapseChecklist(false)
        && "4 installed \u00b7 All core tools detected".equals(HomeUiState.formatDownloadHubSummary(4, 0))
        && "2 installed \u00b7 2 missing".equals(HomeUiState.formatDownloadHubSummary(2, 2))
        && bottomNavXml.contains("@drawable/ic_oui_home_outline")
        && bottomNavXml.contains("@string/sesl_nav_home")
        && bottomNavXml.contains("@drawable/ic_oui_apps_outline")
        && bottomNavXml.contains("@string/features_tab")
        && bottomNavXml.contains("@drawable/ic_oui_settings_outline")
        && bottomNavXml.contains("@string/settings_tab")
        && toolbarMenuXml.contains("action_find_feature")
        && toolbarMenuXml.contains("action_buy_me_coffee")
        && toolbarMenuXml.contains("action_december_snow")
        && toolbarMenuXml.contains("action_bug_report")
        && !toolbarMenuXml.contains("action_install_tour")
        && !toolbarMenuXml.contains("action_run_auto_setup")
        && !toolbarMenuXml.contains("action_check_updates")
        && fullBridgeUiSrc.contains("\"Setup complete\"")
        && fullBridgeUiSrc.contains("\"1. Root & Hook Manager\"")
        && fullBridgeUiSrc.contains("\"2. Enable & Tick Scope\"")
        && fullBridgeUiSrc.contains("\"3. Restart Apps & Verify\"")
        && fullBridgeUiSrc.contains("\"Download Modules & Tools\"")
        && fullBridgeUiSrc.contains("\"Managed apps\"")
        && fullBridgeUiSrc.contains("\"Restart & Verify\"")
        && fullBridgeUiSrc.contains("\"Backup & Reset\"")
        && fullBridgeUiSrc.contains("\"Logs & Diagnostics\"")
        && fullBridgeUiSrc.contains("\"Appearance & Haptics\"")
        && fullBridgeUiSrc.contains("\"Updates & Privacy\"")
        && fullBridgeUiSrc.contains("\"About & Credits\"")
        && appsFragSrc.contains("R.string.tour_system")
        && navLabels.contains("name=\"tour_system\">System UI &amp; Lock Screen</string>")
        && appsFragSrc.contains("R.string.tour_smart")
        && navLabels.contains("name=\"tour_smart\">Smart Suggestions &amp; Proactive</string>")
        && appsFragSrc.contains("R.string.tour_gallery")
        && navLabels.contains("name=\"tour_gallery\">Gallery</string>")
        && appsFragSrc.contains("R.string.tour_camera")
        && navLabels.contains("name=\"tour_camera\">Camera</string>")
        && appsFragSrc.contains("R.string.tour_keyboard")
        && navLabels.contains("name=\"tour_keyboard\">Samsung Keyboard &amp; Writing</string>")
        && appsFragSrc.contains("R.string.tour_web")
        && navLabels.contains("name=\"tour_web\">Bixby &amp; Samsung Internet</string>")
        && appsFragSrc.contains("R.string.tour_phone")
        && navLabels.contains("name=\"tour_phone\">Phone, Media &amp; Health</string>")
        && appsFragSrc.contains("R.string.tour_others")
        && navLabels.contains("name=\"tour_others\">Other Samsung Apps</string>")
        && appsFragSrc.contains("R.string.tour_patch_title")
        && navLabels.contains("name=\"tour_patch_title\">System Patches &amp; Advanced</string>")
        && featureHubSrc.contains("addContextualDownloadRow")
        && fullDownloadsSrc.contains("\"Root Managers\"")
        && fullDownloadsSrc.contains("\"Hook Frameworks & Shizuku\"")
        && fullDownloadsSrc.contains("\"AI Models & Gemini Key\"")
        && fullDownloadsSrc.contains("\"Companion APKs & Built-in Modules\"")
        && fullDownloadsSrc.contains("R.string.tour_download")
        && navLabels.contains("name=\"tour_download\">Download or update required apps &amp; modules</string>")
        && fullDownloadsSrc.contains("https://github.com/KernelSU-Next/KernelSU-Next/releases")
        && fullDownloadsSrc.contains("https://shizuku.rikka.app/download/")
        && fullDownloadsSrc.contains("https://aistudio.google.com/apikey")
        && fullDownloadsSrc.contains("Config.URL_KERNELSU")
        && fullDownloadsSrc.contains("Config.URL_MAGISK")
        && fullDownloadsSrc.contains("Config.URL_ZYGISKNEXT")
        && fullDownloadsSrc.contains("Config.URL_VECTOR")
        && fullDownloadsSrc.contains("Config.URL_LSPOSED")
        && fullDownloadsSrc.contains("Config.URL_GEMMA_MODEL")
        && fullDownloadsSrc.contains("ContributorLinks.LABS_RELEASE")
        && !FeatureSearch.find("december snow", false, java.util.Collections.emptyMap()).isEmpty()
        && "Theme".equals(FeatureSearch.find("dark mode", false, java.util.Collections.emptyMap()).get(0).title)
        && "App language".equals(FeatureSearch.find("locale", false, java.util.Collections.emptyMap()).get(0).title)
        && !FeatureSearch.find("kernelsu", false, java.util.Collections.emptyMap()).isEmpty()
        && !playBridgeCheckSrc.contains("KernelSU")
        && !playBridgeCheckSrc.contains("ZygiskNext")
        && !playBridgeCheckSrc.contains("LSPosed"));
    String settingsActSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/SettingsActivity.java"));
    String scrollHeaderSrc = java.nio.file.Files.readString(
        java.nio.file.Path.of("app/src/main/java/uk/localresearch/oneuimodule2/ScrollHeader.java"));
    check("Tab switches use an explicit exit and reset the incoming page offset",
        settingsActSrc.contains("tx.setCustomAnimations(fade ? R.animator.peer_tab_enter : immediate")
        && settingsActSrc.contains("root.setTranslationX(0f)"));
    check("The scroll header follows the active list and protects fixed controls",
        settingsActSrc.contains("scrollHeader.bind(pageScroller(page))")
        && settingsActSrc.contains("((BaseSeslPrefsFragment) page).getListView()")
        && settingsActSrc.contains("returning ? pageScroller(destination) : null")
        && scrollHeaderSrc.contains("removeOnScrollListener(listListener)")
        && scrollHeaderSrc.contains("IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS"));
    check("Header drawing stays inside the bar and honours reduced motion",
        scrollHeaderSrc.contains("ValueAnimator.areAnimatorsEnabled()")
        && scrollHeaderSrc.contains("surface = context.getColor(R.color.oneui_background)")
        && scrollHeaderSrc.contains("setBackgroundColor(surface)")
        && scrollHeaderSrc.contains("scroll.getOverlay().add(rowFade)")
        && scrollHeaderSrc.contains("scroll.getOverlay().remove(rowFade)")
        && scrollHeaderSrc.contains("rowFade.setBounds(0, inset, scroll.getWidth(), inset + depth)")
        && !scrollHeaderSrc.contains("lp.topMargin -=")
        && !scrollHeaderSrc.contains("canvas.drawColor("));
    check("v4.8.22 removes animated outer glow from all Restart and Home setup utility buttons while keeping Ask Gemini and Preview glows",
        !settingsActSrc.contains("AiGlowButtonFrame.wrap(pendingBarAction")
        && !fullBridgeUiSrc.contains("AiGlowButtonFrame.wrap(btnReview")
        && !fullBridgeUiSrc.contains("AiGlowButtonFrame.wrap(btnPrimary")
        && !featureHubSrc.contains("Style.MUSIC,\n                    \"Restart System UI now\"")
        && !headlineFragSrc.contains("Style.MUSIC,\n                \"Restart System UI now\"")
        && featureHubSrc.contains("AiGlowButtonFrame.Style.GEMINI")
        && headlineFragSrc.contains("AiGlowButtonFrame.Style.GEMINI")
        && headlineFragSrc.contains("\"Preview glow: \""));
        check("Persian resources include proactive strings and keep technical identifiers",
            faAll.contains("proactive_toggle_title")
            && faAll.contains("GOOGLE_OPENAI")
            && faAll.contains("%1$s")
            && faAll.contains("OneUi Pro"));
    } catch (Exception xmlFail) {
        check("values-fa/strings.xml is well-formed XML", false);
    }

    System.out.println(fails==0 ? "ALL PASS" : fails+" FAILED"); System.exit(fails);
  }
}
