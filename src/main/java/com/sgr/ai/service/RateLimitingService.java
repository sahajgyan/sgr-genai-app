package com.sgr.ai.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * How many AI jobs one person may start in any minute, because every job costs money. Several at once are fine as long
 * as the minute's total is not used up.
 */
@Service
public class RateLimitingService {

    private static final long MINUTE = 60_000;

    private final Map<String, Deque<Long>> started = new ConcurrentHashMap<>();
    private final int perMinute;

    public RateLimitingService(@Value("${app.rate-limit.permits-per-minute:20}") int perMinute) {
        this.perMinute = perMinute;
    }

    /**
     * @return 0 when the job may start, else the seconds until the next one may
     */
    public long secondsToWait(String user) {
        return secondsToWait(user, System.currentTimeMillis());
    }

    long secondsToWait(String user, long now) {
        if (started.size() > 10_000) {
            started.keySet().forEach(u -> started.computeIfPresent(u, (k, times) -> times.isEmpty() || times.peekLast() <= now - MINUTE ? null : times));
        }
        long[] wait = { 0 };
        started.compute(user, (k, was) -> {
            Deque<Long> times = was == null ? new ArrayDeque<>() : was;
            while (!times.isEmpty() && times.peekFirst() <= now - MINUTE) {
                times.removeFirst();
            }
            if (times.size() < perMinute) {
                times.addLast(now);
            } else {
                wait[0] = Math.max(1, (times.peekFirst() + MINUTE - now + 999) / 1000);
            }
            return times;
        });
        return wait[0];
    }
}
