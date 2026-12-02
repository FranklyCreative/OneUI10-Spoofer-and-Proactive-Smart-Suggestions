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
    check("prompt has fields", GemmaRuntime.buildPrompt("com.x","T","body").contains("App: com.x") );
    List<Suggestion> rules = SuggestionRules.fromNotification("com.bank", "Security", "Your verification code is 123456");
    check("rules OTP still works", rules.size()==1 && rules.get(0).actionData.equals("123456"));
    System.out.println(fails==0 ? "ALL PASS" : fails+" FAILED"); System.exit(fails);
  }
}
