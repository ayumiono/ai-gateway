package com.mysteel.ai.gateway.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.web.server.ServerWebExchange;

import com.fasterxml.jackson.databind.JsonNode;
import com.mysteel.ai.gateway.advisor.DefaultAroundAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.Advisor;
import com.mysteel.ai.gateway.advisor.api.BaseAdvisorChain;
import com.mysteel.ai.gateway.model.ErrorMessage.BussinessException;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoRandomUtil;

import io.micrometer.observation.ObservationRegistry;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Slf4j
public class ProxyExchangeContext {

    private final ServerWebExchange exchange;
    
    @Getter
    private final String requestTrackId;

    private DefaultAroundAdvisorChain.Builder builder = new DefaultAroundAdvisorChain.Builder(ObservationRegistry.NOOP);

    public static ProxyExchangeContext from(ServerWebExchange exchange) {
        return new ProxyExchangeContext(exchange);
    }

    private ProxyExchangeContext(ServerWebExchange exchange) {
        this.exchange = exchange;
        this.requestTrackId = UUID.randomUUID().toString();
//        this.requestTrackId = ArmoIdUtil.getSnowflakeNextIdStr();
    }

    public ProxyExchangeContext addAdvisors(Advisor... advisors) {
        builder.pushAll(Arrays.asList(advisors));
        return this;
    }

    public Flux<DataBuffer> execute() {
        BaseAdvisorChain advisorChain = builder.build();
        return ReactiveSecurityContextHolder.getContext().filter((c) -> c.getAuthentication() != null)
                .switchIfEmpty(Mono.error(new RuntimeException("authenticate failed")))// FIXME
                .map(SecurityContext::getAuthentication).flatMapMany(authentication -> {
                    // 将鉴权信息保存到上下文中
                    this.setAPIKey((APIKey) authentication);
                    return exchange.getRequest().getBody().flatMap(body -> {
                        byte[] bytes = new byte[body.readableByteCount()];
                        body.read(bytes);
                        DataBufferUtils.release(body);
                        this.originalRequestBody = bytes;
                        this.originalRequestHeaders = exchange.getRequest().getHeaders();

                        resetHttpProxyRequest();

                        String apiName = exchange.getRequest().getPath().toString();
                        this.setContext(CTX_ORIGINAL_API_PATH, apiName);

                        this.checkFallbackForbidden();
                        
                        if (this.checkStream()) {
                            // 将advisor chain执行Scheduler从springWebflux reactor scheduler
                            // 切换成boundedElastic，以支持某些advisor中的block操作
                            return Mono.just(this).publishOn(Schedulers.boundedElastic()).flatMapMany(ctx -> {
                                return advisorChain.nextStream(this);
                            }).onErrorResume(throwable -> {
                                if (throwable instanceof BussinessException) {
                                    ErrorMessage msg = ((BussinessException) throwable).getError();
                                    this.setResponseStatusCode(msg.code());
                                    return Flux.just(this.wrapperJsonBody(msg));
                                } else {
                                    // 对非业务异常统一响应为System error
                                    log.error(throwable.getMessage(), throwable);
                                    this.setResponseStatusCode(ErrorMessage.SYSTEM_ERROR.code());
                                    return Flux.just(this.wrapperJsonBody(ErrorMessage.SYSTEM_ERROR));
                                }
                            });
                        } else {
                            // 将advisor chain执行Scheduler从springWebflux reactor scheduler
                            // 切换成boundedElastic，以支持某些advisor中的block操作
                            return Mono.just(this).publishOn(Schedulers.boundedElastic()).flatMapMany(ctx -> {
                                return Flux.from(advisorChain.nextCall(this));
                            }).onErrorResume(throwable -> {
                                if (throwable instanceof BussinessException) {
                                    ErrorMessage msg = ((BussinessException) throwable).getError();
                                    this.setResponseStatusCode(msg.code());
                                    return Mono.just(this.wrapperJsonBody(msg));
                                } else {
                                    // 对非业务异常统一响应为System error
                                    log.error(throwable.getMessage(), throwable);
                                    this.setResponseStatusCode(ErrorMessage.SYSTEM_ERROR.code());
                                    return Mono.just(this.wrapperJsonBody(ErrorMessage.SYSTEM_ERROR));
                                }
                            });
                        }
                    });
                });
    }

    private HttpHeaders originalRequestHeaders;

    private byte[] originalRequestBody;

    /**
     * 重置转发HTTP Request数据
     */
    public void resetHttpProxyRequest() {
        this.requestBody = this.originalRequestBody;
        this.httpRequestHeaders = new HttpHeaders();
        this.httpRequestHeaders.addAll(originalRequestHeaders);
    }

    /**
     * 请求头
     */
    @Getter
    private HttpHeaders httpRequestHeaders;

    public void replaceHttpRequestHeader(String headName, String headValue) {
        this.httpRequestHeaders.replace(headName, ArmoCollUtil.newArrayList(headValue));
    }

    public void removeHttpRequestHeader(String headName) {
        this.httpRequestHeaders.remove(headName);
    }

    @Getter
    private byte[] requestBody;

    public void replaceHttpRequestBody(byte[] bytes) {
        this.requestBody = bytes;
    }

    private HttpHeaders responseHeaders;

    public HttpHeaders getOriginalResponseHeaders() {
        return this.responseHeaders;
    }

    public void setOriginalResponseHeaders(HttpHeaders responseHeaders) {
        this.responseHeaders = new HttpHeaders();
        this.responseHeaders.addAll(responseHeaders);
    }
    
    public void writeResponseHeaders() {
        this.exchange.getResponse().getHeaders().addAll(this.responseHeaders);
    }

    public void setResponseStatusCode(int statusCode) {
        this.exchange.getResponse().setRawStatusCode(statusCode);
    }

    /**
     * 跨advisor上下文传递
     */
    private final Map<String, Object> context = new HashMap<>();

    public static final String CTX_ORIGINAL_API_PATH = "apiPath";
    public static final String CTX_API_NAME = "apiName";
    public static final String CTX_LLM_PROVIDER_DOMAIN = "domain";
    public static final String CTX_MODEL = "model";
    public static final String CTX_MODEL_USED = "modelUsed";
    public static final String CTX_API_KEY = "apiKey";
    public static final String CTX_IS_STREAM = "isStream";
    public static final String CTX_ALLOW_FALLBACK = "allowFallback";
    // 访问LLM供应商的apiToken
    public static final String CTX_API_TOKEN = "apiToken";
    public static final String CTX_ACTIVE_PROVIDER = "activeProvider";
    public static final String CTX_SKIP_TRANSFORMATION = "skipTransformation";
    public static final String CTX_LLM_PROVIDER_FALLBACK_REASON = "fallbackReason";

    public void setContext(String key, Object value) {
        this.context.put(key, value);
    }

    public String getString(String key) {
        return (String) this.context.get(key);
    }

    public APIKey getAPIKey() {
        return (APIKey) this.context.get(CTX_API_KEY);
    }

    public void setAPIKey(APIKey apiKey) {
        this.context.put(CTX_API_KEY, apiKey);
    }

    public String getAPITokenInUse() {
        return this.getString(CTX_API_TOKEN);
    }

//    public void setAPITokenInUse(String apiToken) {
//        this.context.put(CTX_API_TOKEN, apiToken);
//    }

    /**
     * 是否已经尝试过此provider
     * @param provider
     * @return
     */
    public boolean hasnotTryYet(LLMProvider provider) {
        return !this.llmFallbackHistory.containsKey(provider);
    }
    
    public LLMProvider getActiveProvider() {
        return (LLMProvider) this.context.get(CTX_ACTIVE_PROVIDER);
    }
    
    public boolean provider(LLMProvider provider) {
        synchronized (provider) {
            if (provider.isAvailable()) {//double check 保证必能拿到一个可用的apiToken(或者本身就不需要apiToken)
                if (!this.llmFallbackHistory.containsKey(provider)) {
                    if (ArmoCollUtil.isEmpty(provider.getProviderConfig().getApiTokens())) {
                        this.llmFallbackHistory.put(provider, new HashSet<String>());
                        this.context.put(CTX_ACTIVE_PROVIDER, provider);
                        return true;
                    }
                    String apiToken = provider.getProviderConfig().getApiTokens().get(ArmoRandomUtil.randomInt(0, provider.getProviderConfig().getApiTokens().size()));
                    this.llmFallbackHistory.put(provider, ArmoCollUtil.newHashSet(apiToken));
                    this.context.put(CTX_ACTIVE_PROVIDER, provider);
                    this.context.put(CTX_API_TOKEN, apiToken);
                    return true;
                }
                
                if (ArmoCollUtil.isEmpty(provider.getProviderConfig().getApiTokens())) {
                    this.context.put(CTX_ACTIVE_PROVIDER, provider);
                    return true;
                }
                
                String apiToken = provider.getProviderConfig().getApiTokens().get(ArmoRandomUtil.randomInt(0, provider.getProviderConfig().getApiTokens().size()));
                this.context.put(CTX_ACTIVE_PROVIDER, provider);
                this.context.put(CTX_API_TOKEN, apiToken);
                this.llmFallbackHistory.get(provider).add(apiToken);
                return true;
            }
            return false;
        }
    }

    public boolean attemptProvider(LLMProvider provider) {
        synchronized (provider) {
            if (provider.isAvailable()) {//double check 保证必能拿到一个可用的apiToken
                if (!this.llmFallbackHistory.containsKey(provider)) {
                    if (ArmoCollUtil.isEmpty(provider.getProviderConfig().getApiTokens())) {
                        this.llmFallbackHistory.put(provider, new HashSet<String>());
                        this.context.put(CTX_ACTIVE_PROVIDER, provider);
                        return true;
                    }
                    String apiToken = provider.getProviderConfig().getApiTokens().get(ArmoRandomUtil.randomInt(0, provider.getProviderConfig().getApiTokens().size()));
                    this.llmFallbackHistory.put(provider, ArmoCollUtil.newHashSet(apiToken));
                    this.context.put(CTX_ACTIVE_PROVIDER, provider);
                    this.context.put(CTX_API_TOKEN, apiToken);
                    return true;
                }
                
                Set<String> apiTokenAlreadyRetried = this.llmFallbackHistory.get(provider);
                if (provider.getProviderConfig().getApiTokens() == null ) {
                    this.context.put(CTX_ACTIVE_PROVIDER, provider);
                    return true;
                }
                List<String> apiTokenNoRetriedYet = new ArrayList<>();
                for (String apiToken : provider.getProviderConfig().getApiTokens()) {
                    if (!apiTokenAlreadyRetried.contains(apiToken)) {
                        apiTokenNoRetriedYet.add(apiToken);
                    }
                }
                if (ArmoCollUtil.isEmpty(apiTokenNoRetriedYet)) {
                    return false;
                }
                String apiToken = apiTokenNoRetriedYet.get(ArmoRandomUtil.randomInt(0, apiTokenNoRetriedYet.size()));
                this.context.put(CTX_ACTIVE_PROVIDER, provider);
                this.context.put(CTX_API_TOKEN, apiToken);
                this.llmFallbackHistory.get(provider).add(apiToken);
                return true;
            }
        }
        return false;
    }

    public Throwable getFallbackReason() {
        return (Throwable) this.context.get(CTX_LLM_PROVIDER_FALLBACK_REASON);
    }

    public void fallbackReason(Throwable reason) {
        this.context.put(CTX_LLM_PROVIDER_FALLBACK_REASON, reason);
    }

    public DataBuffer wrapper(byte[] body) {
        return this.exchange.getResponse().bufferFactory().wrap(body);
    }

    public DataBuffer wrapperJsonBody(Object entity) {
        return this.exchange.getResponse().bufferFactory().wrap(JacksonUtils.mustWriteValueAsBytes(entity));
    }

    /**
     * @deprecated
     */
    public void dontReadResponseBody() {
        this.context.put("needResponseBody", false);
    }

    private boolean checkStream() {
        Optional<JsonNode> streamF = JacksonUtils.get(this.requestBody, "stream");
        if (streamF.isPresent()) {
            boolean isStream = streamF.get().asBoolean();
            this.setContext(CTX_IS_STREAM, isStream);
            return isStream;
        } else {
            this.setContext(CTX_IS_STREAM, false);
            return false;
        }
    }

    public boolean isStream() {
        return (boolean) this.context.get(CTX_IS_STREAM);
    }

    private Map<LLMProvider, Set<String>> llmFallbackHistory = new HashMap<>();
    
    public boolean needTransformation() {
        if (this.context.containsKey(CTX_SKIP_TRANSFORMATION)) {
            return (boolean) context.get(CTX_SKIP_TRANSFORMATION);
        }
        return false;
    }

    private boolean checkFallbackForbidden() {
        var ref = new AtomicReference<byte[]>(this.requestBody);
        Optional<JsonNode> allowFallbackF = JacksonUtils.getAndRemovePath(ref, "allow_fallback");
        if (allowFallbackF.isPresent()) {
            boolean allowFallback = allowFallbackF.get().asBoolean();
            this.setContext(CTX_ALLOW_FALLBACK, allowFallback);
            this.requestBody = ref.get();
            return allowFallback;
        } else if (this.httpRequestHeaders.containsKey("X-Allow-Fallback")) {
            boolean allowFallback = Boolean.parseBoolean(this.httpRequestHeaders.getFirst("X-Allow-Fallback"));
            this.httpRequestHeaders.remove("X-Allow-Fallback");
            this.setContext(CTX_ALLOW_FALLBACK, allowFallback);
            return allowFallback;
        } else {
            this.setContext(CTX_ALLOW_FALLBACK, true);// 默认允许fallback
            return false;
        }
    }

    public boolean isFallbackForbidden() {
        return !(boolean) this.context.get(CTX_ALLOW_FALLBACK);
    }
}
