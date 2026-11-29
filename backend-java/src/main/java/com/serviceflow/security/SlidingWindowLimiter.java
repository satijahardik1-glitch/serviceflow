package com.serviceflow.security;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Small in-memory sliding-window rate limiter (per JVM). For multi-instance deployments put a shared limiter
 * (Redis / API gateway / reverse proxy) in front; this still protects each instance against brute force.
 */
public final class SlidingWindowLimiter {

    private final Map<String, Deque<Long>> hits = new HashMap<>();

    private Deque<Long> prune(String key, long windowSeconds, long now) {
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        long cutoff = now - windowSeconds * 1_000_000_000L;
        while (!q.isEmpty() && q.peekFirst() < cutoff) {
            q.pollFirst();
        }
        return q;
    }

    public synchronized int count(String key, long windowSeconds) {
        return prune(key, windowSeconds, System.nanoTime()).size();
    }

    public synchronized void add(String key) {
        hits.computeIfAbsent(key, k -> new ArrayDeque<>()).addLast(System.nanoTime());
    }

    /** Records a hit and returns true if it is within {@code limit} per {@code windowSeconds}. */
    public synchronized boolean allow(String key, int limit, long windowSeconds) {
        long now = System.nanoTime();
        Deque<Long> q = prune(key, windowSeconds, now);
        if (q.size() >= limit) {
            return false;
        }
        q.addLast(now);
        return true;
    }

    public synchronized void clear(String key) {
        hits.remove(key);
    }

    public synchronized void reset() {
        hits.clear();
    }
}
