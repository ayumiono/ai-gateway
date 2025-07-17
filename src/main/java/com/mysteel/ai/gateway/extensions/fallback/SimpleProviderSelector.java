package com.mysteel.ai.gateway.extensions.fallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.config.LLMs;
import com.mysteel.ai.gateway.extensions.guard.RedisRequestRateLimiter;
import com.mysteel.ai.gateway.model.ErrorMessage.BussinessException;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.bge_m3.BgeM3Provider;
import com.mysteel.ai.gateway.provider.deepseek.DeepseekProvider;
import com.mysteel.ai.gateway.provider.exceptions.LLMProviderUnavailableException.APITokenUnavailable;
import com.mysteel.ai.gateway.provider.moonshot.MoonshotProvider;
import com.mysteel.ai.gateway.provider.openai.OpenAIProvider;
import com.mysteel.ai.gateway.provider.qwen.QwenProvider;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * 1. 优先选择没有超过并发限制的
 * 2. 优先选择优先级最高的
 * 3. 优先级相同时Round Robin
 */
@Component
@ConfigurationProperties(prefix = "llms")
@Configuration
@Slf4j
public class SimpleProviderSelector implements InitializingBean {
    
    @Autowired
    private RestClient restClient;
    public void handleUnavailableApiToken(ProxyExchangeContext exchangeContext) {
        exchangeContext.getActiveProvider().onUnavailableApiToken(exchangeContext.getAPITokenInUse(), this.restClient);
    }
    
    @Autowired
    private LLMs llms;
    private List<LLMProvider> providers;

    @Autowired
    private RedisRequestRateLimiter requestRateLimiter;
    
    private final AtomicInteger providerRoundRobinIndex = new AtomicInteger(0);
    
    public Mono<LLMProvider> candidate(ProxyExchangeContext exchangeContext) {
        
        String model = exchangeContext.getString(ProxyExchangeContext.CTX_MODEL);
        
        List<LLMProvider> candidates = providers.stream()
                .filter(provider -> provider.canHandle(model))//过滤掉没有提供此模型的
                .filter(LLMProvider::isAvailable).toList();//过滤掉不可用的
        if (ArmoCollUtil.isEmpty(candidates)) {
            return Mono.error(BussinessException.ALL_PROVIDER_FAILED);
        }
        if (candidates.size() == 0) {
            log.warn("[{}] no available llm provider found, cause all provider set as unavailable", exchangeContext.getRequestTrackId());
            return Mono.error(BussinessException.ALL_PROVIDER_FAILED);
        }
        
        Throwable reason = exchangeContext.getFallbackReason();
        if (reason != null ) {
            //如果是因为APITokenUnavailable，优先选择和上次相同的llm provider，只进行api token的切换。并且也不需要判断provider rate limit
            if (reason instanceof APITokenUnavailable) {
                LLMProvider keepTheSameProvider =  exchangeContext.getActiveProvider();
                if (keepTheSameProvider.attemptOfferApiTokenTo(exchangeContext)) {
                    return Mono.just(keepTheSameProvider);
                }
            }
            //否则都进行llm provider切换
            //如果请求标识了禁止供应商切换，则直接返回错误消息
            if (exchangeContext.isFallbackForbidden()) {
                //不切换provider，直接返回错误 FIXME
                return Mono.error(BussinessException.ALL_PROVIDER_FAILED);
            } else {
                //切换provider前过滤掉已经尝试过的provider
                candidates = candidates.stream().filter(exchangeContext::hasnotTryYet).toList();
            }
        }
        if (candidates.size() == 0) {
            log.warn("[{}] no available llm provider found", exchangeContext.getRequestTrackId());
            return Mono.error(BussinessException.ALL_PROVIDER_FAILED);
        }
        
        Map<Integer, List<LLMProvider>> priorityGroups = candidates.stream().collect(Collectors.groupingBy((provider) -> {
            return provider.getProviderConfig().getPriority();
        }));
        List<Integer> sortedPriority =  priorityGroups.keySet().stream().sorted((t1, t2) -> {return t2 - t1;}).collect(Collectors.toList());
        int thisIndex = Math.abs(providerRoundRobinIndex.getAndIncrement());
        //相同优先级如果存在多个供应商，则用Round Robin LoadBalancer
        for (Integer priority : sortedPriority) {
            List<LLMProvider> candidatesWithSamePriority = priorityGroups.get(priority);
            
            //Round Robin LoadBalancer，同时也要考虑到并不是Round Robin选中的供应商就是可用的，触发并发限制的也不行
            //所以这里增加一个for逻辑，最多进行candidatesWithSamePriority.size()次轮询
            int index = thisIndex;
            for(int i = 0; i < candidatesWithSamePriority.size(); i++) {
                LLMProvider provider;
                if (candidatesWithSamePriority.size() > 1) {
                    provider = candidatesWithSamePriority.get(index % candidatesWithSamePriority.size());
                } else {
                    provider = candidatesWithSamePriority.get(0);
                }
                boolean isAllowed = false;
                if (provider.getProviderConfig().getConcurrentCapability() <= 0) {
                    isAllowed = true;
                } else {
                    var rr = requestRateLimiter.isAllowed("llm_provider", provider.getProviderConfig().getId(), 
                            provider.getProviderConfig().getConcurrentCapability()).block();
                    isAllowed = rr.isAllowed();
                }
                if (isAllowed && exchangeContext.provider(provider)) {
                    return Mono.just(provider);
                } else {
                    log.warn("[{}] [{}] rate limit", exchangeContext.getRequestTrackId(), provider.id());
                }
                index += 1;
            }
        }
        return Mono.error(BussinessException.ALL_PROVIDER_FAILED);
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        this.providers = new ArrayList<>();
        this.llms.getProviders().forEach(providerCfg -> {
            if (ArmoCollUtil.isEmpty(providerCfg.getApiTokens())) {
                if (providerCfg.getFailover().isEnabled()) {
                    log.warn("{} has no apiTokens, api token failover forced to false", providerCfg.getId());
                    providerCfg.getFailover().setEnabled(false);
                }
            }
            LLMProvider instance = null;
            switch (providerCfg.getType()) {
            case "qwen": 
                instance = new QwenProvider(providerCfg);
                break;
            case "deepseek":
                instance = new DeepseekProvider(providerCfg);
                break;
            case "moonshot":
                instance = new MoonshotProvider(providerCfg);
                break;
            case "openai":
                instance = new OpenAIProvider(providerCfg);
                break;
            case "bge_m3":
                instance = new BgeM3Provider(providerCfg);
                break;
            default:
                throw new IllegalArgumentException("Unexpected value: " + providerCfg.getType());
            }
            this.providers.add(instance);
        });
    }
}
