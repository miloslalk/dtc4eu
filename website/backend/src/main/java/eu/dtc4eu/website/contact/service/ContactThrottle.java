package eu.dtc4eu.website.contact.service;

import eu.dtc4eu.website.common.error.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Caps the anonymous contact form: {@value #MAX_PER_ADDRESS} submissions per
 * address and {@value #MAX_TOTAL} in all within {@link #WINDOW}, so a script
 * cannot fill the database or bury the CMS inbox. The total cap also bounds a
 * flood spread over many addresses; real visitors then wait for the window.
 * In-memory like {@link eu.dtc4eu.website.security.LoginThrottle}; the address
 * comes from Caddy's X-Forwarded-For (forward-headers-strategy=native in prod).
 */
@Component
public class ContactThrottle {

    static final int MAX_PER_ADDRESS = 5;
    static final int MAX_TOTAL = 100;
    static final Duration WINDOW = Duration.ofHours(1);
    private static final String TOTAL_KEY = "*";
    private static final int PRUNE_ABOVE = 10_000;

    private final Map<String, Deque<Instant>> submissions = new ConcurrentHashMap<>();
    private final Clock clock;

    public ContactThrottle() {
        this(Clock.systemUTC());
    }

    ContactThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Counts one submission from the address, or throws 429 when the address or the site is over its limit. */
    public synchronized void acquire(String address) {
        Instant now = clock.instant();
        Instant since = now.minus(WINDOW);
        if (submissions.size() > PRUNE_ABOVE) {
            submissions.values().removeIf(times -> times.isEmpty() || times.peekLast().isBefore(since));
        }
        String key = "a:" + address;
        if (recent(key, since) >= MAX_PER_ADDRESS || recent(TOTAL_KEY, since) >= MAX_TOTAL) {
            throw new TooManyRequestsException("Too many messages. Please try again later.");
        }
        submissions.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>()).addLast(now);
        submissions.computeIfAbsent(TOTAL_KEY, k -> new ConcurrentLinkedDeque<>()).addLast(now);
    }

    private int recent(String key, Instant since) {
        Deque<Instant> times = submissions.get(key);
        if (times == null) {
            return 0;
        }
        while (!times.isEmpty() && times.peekFirst().isBefore(since)) {
            times.pollFirst();
        }
        return times.size();
    }
}
