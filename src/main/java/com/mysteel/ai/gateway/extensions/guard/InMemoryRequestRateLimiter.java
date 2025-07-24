package com.mysteel.ai.gateway.extensions.guard;

import java.util.HashMap;
import java.util.Map;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor
public class InMemoryRequestRateLimiter implements RequestRateLimiter {
    
    private final double replenishRate;

    private static class TokenBucketRateLimiter {

        private final long capacity;
        private final double refillRatePerSecond; // tokens per second
        @Getter
        private long availableTokens;
        private long lastRefillTimeStamp;

        public TokenBucketRateLimiter(long capacity, double refillRatePerSecond) {
            this.capacity = capacity;
            this.refillRatePerSecond = refillRatePerSecond;
            this.availableTokens = capacity; // Start with a full bucket
            this.lastRefillTimeStamp = System.currentTimeMillis();
        }

        public synchronized boolean tryAcquire() {
            refill();
            if (availableTokens > 0) {
                availableTokens--;
                return true;
            }
            return false;
        }
        
        private void refill() {
            long now = System.currentTimeMillis();
            long elapsedTime = now - lastRefillTimeStamp;
            if (elapsedTime > 0) {
                long tokensToAdd = (long) ((elapsedTime / 1000) * refillRatePerSecond);
                if (tokensToAdd > 0) {
                    availableTokens = Math.min(capacity, availableTokens + tokensToAdd);
                    lastRefillTimeStamp = now;
                }
            }
        }
    }

    private Map<String, TokenBucketRateLimiter> cache = new HashMap<>();

    @Override
    public synchronized Mono<RateLimiterResponse> isAllowed(String scope, String id, double burstCapacity) {

        if (!cache.containsKey(id)) {
            cache.put(scope + ":" + id, new TokenBucketRateLimiter((long) burstCapacity, replenishRate));
        }
        TokenBucketRateLimiter limiter = cache.get(scope + ":" + id);
        return limiter.tryAcquire() ? Mono.just(new RateLimiterResponse(true, limiter.getAvailableTokens(), "local")) : Mono.just(new RateLimiterResponse(false, limiter.getAvailableTokens(), "local"));
    }

}
