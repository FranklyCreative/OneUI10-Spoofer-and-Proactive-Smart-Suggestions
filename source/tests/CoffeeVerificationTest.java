package uk.localresearch.oneuimodule2;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import static uk.localresearch.oneuimodule2.CoffeeVerification.Outcome.*;

/** Standalone JVM checks for the optional support build. Uses no Android, checkout or network. */
public final class CoffeeVerificationTest {
    private static int passed;

    private static void expect(boolean value, String description) {
        if (!value) throw new AssertionError(description);
        System.out.println("PASS " + description);
        passed++;
    }

    private static String reply(String text) throws IOException {
        return CoffeeVerification.readReply(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    public static void main(String[] args) throws Exception {
        long day = CoffeeVerification.DAY;
        long now = 30 * day;
        expect(!CoffeeVerification.due(false, false, 0L, 0L, now), "No automatic request without an entitlement or checkout");
        expect(CoffeeVerification.due(false, true, 0L, 0L, now), "One check on returning from the browser");
        expect(!CoffeeVerification.due(false, true, 0L, now, now + 2 * day), "An incomplete checkout requires an explicit retry");
        expect(!CoffeeVerification.due(true, false, now, 0L, now + day - 1), "Existing verified users retain the daily schedule");
        expect(CoffeeVerification.due(true, false, now, 0L, now + day), "Daily check at the boundary");
        expect(!CoffeeVerification.due(true, false, now - day, now, now + 1), "Offline failure does not trigger a check on each resume");
        expect(CoffeeVerification.due(true, false, now - day, now, now + day), "A scheduled check can recover the next day");
        expect(!CoffeeVerification.due(true, false, now, now, now - 1), "Clock rollback does not flood the service");

        List<String> events = new ArrayList<>();
        Runnable save = () -> events.add("pending");
        Runnable open = () -> events.add("browser");
        Runnable copy = () -> events.add("reference");
        Runnable blocked = () -> { throw new SecurityException("Restricted by device"); };
        expect(!CoffeeVerification.handoff(blocked, open, save) && events.isEmpty(),
                "Blocked clipboard skips both the browser and payment check");
        expect(!CoffeeVerification.handoff(copy, blocked, save) && events.equals(List.of("reference")),
                "Blocked browser never marks checkout pending");
        events.clear();
        expect(CoffeeVerification.handoff(copy, open, save)
                && events.equals(List.of("reference", "browser", "pending")), "Mark pending only after a successful handoff");

        CoffeeVerification jobs = new CoffeeVerification();
        expect(jobs.begin("one", false) && jobs.busy(), "Start background check");
        expect(!jobs.begin("one", false) && !jobs.begin("one", true), "Repeated resumes and taps share one check");
        expect(jobs.finish("one") && !jobs.busy(), "A coalesced tap still receives feedback");
        expect(jobs.begin("one", true) && jobs.finish("one"), "Manual retry is available after completion");

        expect(CoffeeVerification.outcome(reply("active\n"), "one", "one", "one", false) == ACTIVATE, "Verified payment");
        expect(CoffeeVerification.outcome(reply("active"), "two", "one", "one", true) == ACTIVATE, "Explicit successful restore");
        expect(CoffeeVerification.outcome(reply("active"), "two", "one", "new", true) == STALE, "A late restore cannot replace newer state");
        expect(CoffeeVerification.outcome(reply("refunded\r\n"), "one", "one", "one", false) == REVOKE, "Confirmed refund of the current code");
        expect(CoffeeVerification.outcome(reply("refunded"), "old", "old", "new", false) == STALE, "Ignore late refund for an old code");
        expect(CoffeeVerification.outcome(reply("refunded"), "other", "one", "one", true) == UNAVAILABLE, "Another code cannot revoke this entitlement");
        expect(CoffeeVerification.outcome(reply("pending"), "one", "one", "one", false) == PENDING, "Pending does not revoke an entitlement");
        for (String invalid : List.of("", "active\nrefunded", "refunded" + " ".repeat(30) + "invalid", "active\u0000", "á")) {
            expect(CoffeeVerification.outcome(reply(invalid), "one", "one", "one", true) == UNAVAILABLE,
                    "Incomplete or unexpected reply keeps the existing state");
        }
        System.out.println(passed + " checks passed");
    }
}
