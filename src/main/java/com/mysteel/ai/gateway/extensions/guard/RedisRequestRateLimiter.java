package com.mysteel.ai.gateway.extensions.guard;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
public class RedisRequestRateLimiter implements InitializingBean, RequestRateLimiter {
    
    private RedisScript<List<Long>> script;
    
    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;
    
    @Setter
    private RequestRateLimiter fallback;
    
    public Mono<RateLimiterResponse> isAllowed(final String scope, final String id, final double replenishRate, final double burstCapacity) {
        try {
            List<String> keys = getKeys(scope, id);
            List<String> scriptArgs = Arrays.asList(replenishRate + "", burstCapacity + "",
                    Instant.now().getEpochSecond() + "", "1");
            Flux<List<Long>> resultFlux = redisTemplate.execute(this.script, keys, scriptArgs);
            return resultFlux
                    .timeout(Duration.ofMillis(500))//FIXME
                    .reduce(new ArrayList<Long>(), (longs, l) -> {
                        longs.addAll(l);
                        return longs;
                    })
                    .map(results -> {
                        boolean allowed = results.get(0) == 1L;
                        Long tokensLeft = results.get(1);
                        return new RateLimiterResponse(allowed, tokensLeft, "redis");
                    })
                    .onErrorResume(throwable -> {
                        return fallback.isAllowed(scope, id, replenishRate, burstCapacity);
                    });
        } catch (Exception e) {
            log.error("Error determining if user allowed from redis:", e);
            return fallback.isAllowed(scope, id, replenishRate, burstCapacity);
        }
    }
    
    private static List<String> getKeys(final String scope, final String id) {
        String prefix = scope + "_request_rate_limiter.{" + id;
        String tokenKey = prefix + "}.tokens";
        String timestampKey = prefix + "}.timestamp";
        return Arrays.asList(tokenKey, timestampKey);
    }
    
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private RedisScript<List<Long>> redisScript(String path) {
        DefaultRedisScript redisScript = new DefaultRedisScript<>();
        redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource(path)));
        redisScript.setResultType(List.class);
        return redisScript;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        this.script = redisScript("/META-INF/script/request_rate_limiter.lua");
    }
}
