package com.mysteel.ai.gateway.provider.qwen;

import java.net.URI;
import java.util.HashMap;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.Config;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.RequestBodyHandler;
import com.mysteel.ai.gateway.provider.RequestHeadersHandler;
import com.mysteel.ai.gateway.provider.StreamingEventHandler;
import com.mysteel.ai.gateway.provider.TransformRequestBodyHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformRequestHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformResponseBodyHandler;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.StreamingEventHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.provider.openai.model.StreamEvent;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class QwenProvider extends LLMProvider
        implements TransformRequestHeadersHandler, TransformRequestBodyHeadersHandler,
        TransformResponseBodyHandler, RequestBodyHandler, RequestHeadersHandler, StreamingEventHandler {

    public QwenProvider(ProviderConfig providerCfg) {
        super(providerCfg);
    }

    private static final String qwenDefaultDomain = "dashscope.aliyuncs.com";
    private static final String qwenChatCompletionPath = "/api/v1/services/aigc/text-generation/generation";
    private static final String qwenTextEmbeddingPath = "/api/v1/services/embeddings/text-embedding/text-embedding";
    private static final String qwenCompatibleChatCompletionPath = "/compatible-mode/v1/chat/completions";
    private static final String qwenCompatibleCompletionsPath = "/compatible-mode/v1/completions";
    private static final String qwenCompatibleTextEmbeddingPath = "/compatible-mode/v1/embeddings";
    private static final String qwenCompatibleFilesPath = "/compatible-mode/v1/files";
    private static final String qwenCompatibleRetrieveFilePath = "/compatible-mode/v1/files/{file_id}";
    private static final String qwenCompatibleRetrieveFileContentPath = "/compatible-mode/v1/files/{file_id}/content";
    private static final String qwenCompatibleBatchesPath = "/compatible-mode/v1/batches";
    private static final String qwenCompatibleRetrieveBatchPath = "/compatible-mode/v1/batches/{batch_id}";
    private static final String qwenBailianPath = "/api/v1/apps";
    private static final String qwenMultimodalGenerationPath = "/api/v1/services/aigc/multimodal-generation/generation";

    private static final String qwenAsyncAIGCPath = "/api/v1/services/aigc/";
    private static final String qwenAsyncTaskPath = "/api/v1/tasks/";

    @Override
    public String getProviderType() {
        return "qwen";
    }
    
    @Override
    protected void setDefaultCapabilities(ProviderConfig providerCfg) {
        if (providerCfg.getCapabilities() == null) {
            providerCfg.setCapabilities(new HashMap<>());
            providerCfg.getCapabilities().put(Config.PathOpenAIChatCompletions, qwenCompatibleChatCompletionPath);
            providerCfg.getCapabilities().put(Config.PathOpenAIEmbeddings, qwenCompatibleTextEmbeddingPath);
        }
    }

    @Override
    public String getApiName(String path) {
        if (ArmoStrUtil.equalsIgnoreCase(path, Config.PathOpenAIChatCompletions)) {
            return qwenCompatibleChatCompletionPath;
        }
        if (ArmoStrUtil.equalsIgnoreCase(path, Config.PathOpenAIEmbeddings)) {
            return qwenCompatibleTextEmbeddingPath;
        }
        return "";
    }

    @Override
    public byte[] transformResponseBody(ProxyExchangeContext ctx, String apiName, byte[] responseBody)
            throws TransformationException {
        if (this.getProviderConfig().isQwenEnableCompatible()) {
            return responseBody;
        }
        if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIChatCompletions)) {
            return onChatCompletionResponseBody(ctx, responseBody);
        } else if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIEmbeddings)) {
            return onEmbeddingsResponseBody(ctx, responseBody);
        }
        return responseBody;
    }

    @Override
    public StreamEvent onStreamingEvent(ProxyExchangeContext cxt, String apiName, StreamEvent event) throws StreamingEventHandleException {
        if (this.getProviderConfig().isQwenEnableCompatible() || !ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIChatCompletions)) {
            return null;
        }
        log.error("qwen非兼容模式未实现");
        return null;
    }

    @Override
    public void onRequestHeaders(ProxyExchangeContext cxt, String apiName)
            throws RequestHeadersHandleException {
        this.handleRequestHeaders(cxt, apiName);
    }

    @Override
    public void onRequestBody(ProxyExchangeContext cxt, byte[] requestBody, String apiName)
            throws RequestBodyHandleException {
        try {
            handleRequestBody(cxt, apiName, requestBody);
        } catch (TransformationException e) {
            throw new RequestBodyHandleException(e.getMessage(), e);
        }
    }

    @Override
    public byte[] transformRequestBodyHeaders(ProxyExchangeContext ctx, String apiName, byte[] body, HttpHeaders originalRequestHeaders)
            throws TransformationException {
        //是否为兼容模式
        if (this.getProviderConfig().isQwenEnableCompatible()) {
            String model = JacksonUtils.get(body, "model").get().asText();
            String modelInUse = getMappedModel(model);
            byte[] newBody = JacksonUtils.setField(body, "model", modelInUse);
            ctx.setContext(ProxyExchangeContext.CTX_MODEL_USED, modelInUse);
            return newBody;
        }
        if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIChatCompletions)) {
            return onChatCompletionRequestBody(ctx, body, originalRequestHeaders);
        } else if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIEmbeddings)) {
            return onEmbeddingsRequestBody(ctx, body);
        } else {
            return defaultTransformRequestBody(ctx, apiName, body);
        }
    }

    @Override
    public void transformRequestHeaders(ProxyExchangeContext ctx, String apiName) throws TransformationException {
        if (ArmoStrUtil.isBlank(this.getProviderConfig().getDomain())) {
            ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, qwenDefaultDomain);
        } else {
            ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, this.getProviderConfig().getDomain());
        }
        //apiToken
        ctx.replaceHttpRequestHeader("Authorization", "Bearer " + ctx.getAPITokenInUse());
    }
    
    private byte[] onChatCompletionRequestBody(ProxyExchangeContext ctx, byte[] body, HttpHeaders headers) throws TransformationException {
        log.error("qwen非兼容模式未实现");
        return body;
    }
    
    private byte[] onEmbeddingsRequestBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException {
        log.error("qwen非兼容模式未实现");
        return body;
    }
    
    private byte[] onChatCompletionResponseBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException {
        log.error("qwen非兼容模式未实现");
        return body;
    }
    
    private byte[] onEmbeddingsResponseBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException {
        log.error("qwen非兼容模式未实现");
        return body;
    }

    @Override
    protected boolean healthCheck(RestClient client, String apiToken) {
        try {
            ResponseEntity<Void> response = client.post().uri(uriBuilder -> {
                String domain = this.getProviderConfig().getDomain();
                uriBuilder.scheme(this.getProviderConfig().getSchema());
                if (ArmoStrUtil.contains(domain, ":")) {
                    String[] ipAndPort = domain.split(":");
                    uriBuilder.host(ipAndPort[0]);
                    uriBuilder.port(Integer.parseInt(ipAndPort[1]));
                } else {
                    uriBuilder.host(domain);
                }
                uriBuilder.path(this.getApiName(Config.PathOpenAIChatCompletions));
                URI uri = uriBuilder.build();
                return uri;
            })
            .body(String.format(LLMProvider.healthCheckBody, this.getProviderConfig().getFailover().getHealthCheckModel()))
            .header("Authorization", "Bearer " + apiToken)
            .retrieve()
            .toBodilessEntity();
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

}
