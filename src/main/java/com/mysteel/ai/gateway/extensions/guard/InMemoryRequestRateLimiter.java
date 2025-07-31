package com.mysteel.ai.gateway.extensions.guard;

import java.util.HashMap;
import java.util.Map;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor
@Slf4j
public class InMemoryRequestRateLimiter implements RequestRateLimiter {
    
    private final double replenishRate;

    private static class TokenBucketRateLimiter {
        private final String id;

        private final long capacity;
        private final double refillRatePerSecond; // tokens per second
        @Getter
        private long availableTokens;
        private long lastRefillTimeStamp;

        public TokenBucketRateLimiter(String id, long capacity, double refillRatePerSecond) {
            this.id = id;
            this.capacity = capacity;
            this.refillRatePerSecond = refillRatePerSecond;
            this.availableTokens = capacity; // Start with a full bucket
            this.lastRefillTimeStamp = System.currentTimeMillis();
        }

        public synchronized boolean tryAcquire() {
            refill();
            if (availableTokens > 0) {
                availableTokens--;
                log.debug("【{}】 in memory rate limiter remaining token count is {}", this.id, availableTokens);
                return true;
            }
            log.debug("【{}】 in memory rate limiter token exhausted", this.id);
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
            cache.put(scope + ":" + id, new TokenBucketRateLimiter(id, (long) burstCapacity, replenishRate));
        }
        TokenBucketRateLimiter limiter = cache.get(scope + ":" + id);
        return limiter.tryAcquire() ? Mono.just(new RateLimiterResponse(true, limiter.getAvailableTokens(), "local")) : Mono.just(new RateLimiterResponse(false, limiter.getAvailableTokens(), "local"));
    }

}
