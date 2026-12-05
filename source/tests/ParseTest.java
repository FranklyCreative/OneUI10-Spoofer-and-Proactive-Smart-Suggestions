package uk.localresearch.oneuimodule2;
import java.util.List;
public class ParseTest {
  static int fails = 0;
  static void check(String name, boolean ok){ System.out.println((ok?"PASS ":"FAIL ")+name); if(!ok) fails++; }
  public static void main(String[] a){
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
    check("ai-assist: Writing Assist flags resolved in honeyboard & intellivoiceservice only",
        "0.81".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_LLM_VERSION, 20271, true, false, true, "com.samsung.android.honeyboard"))
        && "3B".equals(Config.resolveFloatingFeature("getString", Config.FF_GENAI_FOUNDATION_MODEL, 20271, true, false, true, "com.samsung.android.intellivoiceservice"))
        && Boolean.TRUE.equals(Config.resolveFloatingFeature("getBoolean", Config.FF_GENAI_OFFLINE_LLM, 20271, true, false, true, "com.samsung.android.honeyboard"))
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
    System.out.println(fails==0 ? "ALL PASS" : fails+" FAILED"); System.exit(fails);
  }
}
