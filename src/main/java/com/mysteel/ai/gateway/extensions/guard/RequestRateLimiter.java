package com.mysteel.ai.gateway.extensions.guard;

import reactor.core.publisher.Mono;

public interface RequestRateLimiter {

    public Mono<RateLimiterResponse> isAllowed(final String scope, final String id, final double replenishRate/*可以理解为qps*/, final double burstCapacity/*可以理解为后台应用并发处理上限，超过该上限会造成性能问题*/);
    
}
