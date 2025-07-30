package com.mysteel.ai.gateway.provider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

import com.google.common.util.concurrent.AtomicDouble;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoRandomUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class LLMProvider implements ApiNameHandler {
    
    protected ProviderConfig providerCfg;
    
    public LLMProvider(ProviderConfig providerCfg) {
        this.providerCfg = providerCfg;
        this.setDefaultCapabilities(this.providerCfg);
    }
    
    public ProviderConfig getProviderConfig() {
        return providerCfg;
    }
    
    private AtomicDouble ttft = new AtomicDouble();
    
    public void caculateTTFT(double currentRequestTtft) {
        double tmp =this.ttft.get();
        double ttft = (tmp + currentRequestTtft) / 2;
        this.tpot.compareAndSet(tmp, ttft);
    }
    
    private AtomicDouble tpot = new AtomicDouble();
    
    public void caculateTPOT(double currentRequestTpot) {
        double tmp =this.tpot.get();
        double tpot = (tmp + currentRequestTpot) / 2;
        this.tpot.compareAndSet(tmp, tpot);
    }
    
	public abstract String getProviderType();
	
	protected boolean isSupportedAPI(String api) {
	    return this.getProviderConfig().getCapabilities().containsKey(api);
	}
	
	public String id() {
	    return this.getProviderConfig().getId();
	}
	
	protected abstract void setDefaultCapabilities(ProviderConfig providerCfg);
	
	@Override
    public String getApiName(String path) {
        if (ArmoCollUtil.isEmpty(this.getProviderConfig().getCapabilities())) {
            return path;
        } 
        return this.getProviderConfig().getCapabilities().get(path);
    }
	
    /**
     * 确保对同一个客户端调用，每次重试，都拿到不一样的apiToken
     * @param ctx
     * @return 如果已没有可用的apiToken了，则返回false
     */
    public synchronized boolean attemptOfferApiTokenTo(ProxyExchangeContext ctx) {
        return ctx.attemptProvider(this);
    }
    
    /**
     * 确保对同一个客户端调用，每次重试，都拿到不一样的apiToken
     * @param ctx
     * @return
     */
    public synchronized void offerApiTokenTo(ProxyExchangeContext ctx) {
        ctx.attemptProvider(this);
    }
    
    private ScheduledExecutorService healthCheckWorker;
    
    private AtomicBoolean avaliable = new AtomicBoolean(true);
    
    public boolean isAvailable() {
        return this.avaliable.get();
    }
    
    private Map<String, Integer> apiTokenFailCounter;
    
    private List<String> unavaliableApiTokens;
    
    private synchronized boolean recordAPITokenFailure(String apiToken) {
        if (apiTokenFailCounter == null ) {
            apiTokenFailCounter = new HashMap<>();
        }
        int failureCount = apiTokenFailCounter.getOrDefault(apiToken, 0) + 1;
        if (failureCount >= this.getProviderConfig().getFailover().getFailureThreshold()) {
            if (unavaliableApiTokens == null) {
                unavaliableApiTokens = new ArrayList<>();
            }
            unavaliableApiTokens.add(apiToken);
            this.getProviderConfig().getApiTokens().remove(apiToken);
            log.warn("llmProvider: [{}] apiToken:[{}] hit failover threshold.", this.id(), apiToken);
            return true;
        } else {
            log.warn("llmProvider: [{}] apiToken:[{}] failureCount:[{}].", this.id(), apiToken, failureCount);
            apiTokenFailCounter.put(apiToken, failureCount);
        }
        return false;
    }
    
    public synchronized void onApiTokenRecovery(String apiToken) {
        this.getProviderConfig().getApiTokens().add(apiToken);
        avaliable.compareAndSet(false, true);
    }
    
    public static final String healthCheckBody = "{"
            + "    \"model\": \"%s\","
            + "    \"messages\": ["
            + "        {"
            + "            \"role\": \"user\","
            + "            \"content\": \"who are you?\""
            + "        }"
            + "    ],"
            + "    \"stream\":\"true\""
            + "}";
    
    protected abstract boolean healthCheck(RestClient client, String apiToken);
    
    private class HealthCheckJob implements Runnable {
        
        private int initDelay = 5000;
        
        private double multiper = 1.2;
        
        private int retry;
        
        private final RestClient restClient;
        
        public HealthCheckJob(String apiToken, RestClient restClient) {
            
            Assert.notNull(healthCheckWorker, "healthCheckWorker cannot be null");
            
            this.apiToken = apiToken;
            this.restClient = restClient;
        }

        private final String apiToken;
        
        @Override
        public void run() {
            retry += 1;
            if (healthCheck(restClient, apiToken)) {
                log.info("llmProvider:[{}] apiToken:[{}] recovery after {} healthCheck", LLMProvider.this.id(), apiToken, retry);
                onApiTokenRecovery(apiToken);
            } else {
                //递归检测
                long nextDelay = 0;
                if (this.initDelay > 60 * 60 * 1000) {
                    nextDelay = ArmoRandomUtil.randomLong(60 * 60 * 1000, this.initDelay);
                } else {
                    long tmp = this.initDelay;
                    this.initDelay *= multiper;
                    nextDelay = ArmoRandomUtil.randomLong(tmp, this.initDelay);
                }
                log.info("llmProvider:[{}] apiToken:[{}] will attempt to retry healthCheck in {} mills for the {}th time", LLMProvider.this.getProviderType(), apiToken, nextDelay, retry + 1);
                healthCheckWorker.schedule(this , nextDelay, TimeUnit.MILLISECONDS);
            }
        }
    }
    
    
    public synchronized void onUnavailableApiToken(String apiToken, RestClient restClient) {
        if (recordAPITokenFailure(apiToken)) {
            if (healthCheckWorker == null) {
                //lazy init healthy check worker
                healthCheckWorker = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable r) {
                        return new Thread(r, LLMProvider.this.id() + "-llmProvider-healthCheck-worker");
                    }
                });
            }
            healthCheckWorker.schedule(new HealthCheckJob(apiToken, restClient), 1000, TimeUnit.MILLISECONDS);
        }
        if (this.getProviderConfig().getApiTokens().size() == 0) {
            //已无可用的apiToken，此provider不能再对外提供服务了
            avaliable.compareAndSet(true, false);
        }
    }
    
	//模板方法
	protected void handleRequestHeaders(ProxyExchangeContext ctx, String apiName) {
	    if (this instanceof TransformRequestHeadersHandler) {
            try {
                ((TransformRequestHeadersHandler) this).transformRequestHeaders(ctx, apiName);
            } catch (TransformationException e) {
                log.error(e.getMessage(), e);
            }
	    }
	}
	
	//模板方法
	protected void handleRequestBody(ProxyExchangeContext ctx, String apiName, byte[] requestBody) throws TransformationException {
	    if (getProviderConfig().isOriginal()) {
	        return;
	    }
	    
	    byte[] newBody = requestBody;
	    if (this instanceof TransformRequestBodyHandler) {
	        newBody = ((TransformRequestBodyHandler) this).transformRequestBody(ctx, requestBody);
	    } else if (this instanceof TransformRequestBodyHeadersHandler) {
	        newBody = ((TransformRequestBodyHeadersHandler) this).transformRequestBodyHeaders(ctx, apiName, requestBody, null);
	    } else {
	        newBody = this.defaultTransformRequestBody(ctx, apiName, requestBody);
	    }
	    ctx.replaceHttpRequestBody(newBody);
	    return;
	}
	
	protected void defaultTransformResponseHeaders(ProxyExchangeContext ctx, HttpHeaders originalResponseHeaders) {
	    if (this.getProviderConfig().isOriginal()) {
	        ctx.dontReadResponseBody();
	    } else {
	        //协议转换会使content-length变化，所以移除掉Content-Length
	        originalResponseHeaders.remove("Content-Length");
	        //a header name can only contain "token" characters, but found invalid character 0x3a at index 0 of header ':status'.
	        //如果LLMProvider自己实现TransformResponseHeadersHandler接口，也需要移除掉此header
	        originalResponseHeaders.remove(":status");
	    }
	}
	
	//默认的请求体转换方法，只做模型映射，用slog替换模型名称，不用序列化和反序列化，提高性能
	protected byte[] defaultTransformRequestBody(ProxyExchangeContext ctx,  String apiName, byte[] requestBody) throws TransformationException {
	    if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIChatCompletions)) {
	        if (ctx.isStream()) {
	            ctx.replaceHttpRequestHeader("Accept", "text/event-stream");
	        }
	    }
	    String model = JacksonUtils.get(requestBody, "model").get().asText();
        String modelInUse = getMappedModel(model);
        log.debug("[{}] model alias is {}, modelToUse is {}", ctx.getRequestTrackId(), model, modelInUse);
        byte[] newBody = JacksonUtils.setField(requestBody, "model", modelInUse);
        ctx.setContext(ProxyExchangeContext.CTX_MODEL_USED, modelInUse);
        return newBody;
	}
	
	public boolean canHandle(String model) {
	    return ArmoStrUtil.isNotBlank(this.getMappedModel(model));
	}
	
	protected String getMappedModel(String model) {
	    //优先等值匹配
	    String modelInUse = this.getProviderConfig().getModelMapping().get(model);
	    if (ArmoStrUtil.isNotBlank(modelInUse)) {
	        return modelInUse;
	    }
	    //其次正则匹配
	    for (String modelAlias : this.getProviderConfig().getModelMapping().keySet()) {
            Pattern p = Pattern.compile(modelAlias);
            Matcher matcher = p.matcher(model);
            if (matcher.find()) {
                modelInUse = this.getProviderConfig().getModelMapping().get(modelAlias);
                return modelInUse;
            }
        }
	    //最后匹配 *
	    return this.getProviderConfig().getModelMapping().get("*");
	}
}
