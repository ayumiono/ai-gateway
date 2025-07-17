package com.mysteel.ai.gateway.provider.bge_m3;

import java.util.HashMap;
import java.util.List;

import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ApiNameHandler;
import com.mysteel.ai.gateway.provider.Config;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.RequestBodyHandler;
import com.mysteel.ai.gateway.provider.RequestHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformRequestBodyHandler;
import com.mysteel.ai.gateway.provider.TransformRequestHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformResponseBodyHandler;
import com.mysteel.ai.gateway.provider.bge_m3.model.EmbeddingReq;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.provider.openai.model.EmbeddingRequest;
import com.mysteel.ai.gateway.utils.JacksonUtils;

public class BgeM3Provider extends LLMProvider implements RequestHeadersHandler, RequestBodyHandler, TransformRequestHeadersHandler, ApiNameHandler, TransformRequestBodyHandler, TransformResponseBodyHandler {

    public BgeM3Provider(ProviderConfig providerCfg) {
        super(providerCfg);
    }

    @Override
    public String getProviderType() {
        return "bge_m3";
    }

    @Override
    protected boolean healthCheck(RestClient client, String apiToken) {
        return false;
    }

    @SuppressWarnings("unchecked")
    @Override
    public byte[] transformRequestBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException {
        EmbeddingRequest<List<String>> openaiReq = JacksonUtils.jsonToObject(new String(body), EmbeddingRequest.class);
        EmbeddingReq req = new EmbeddingReq(openaiReq.input(), true, true, true);
        return JacksonUtils.mustWriteValueAsBytes(req);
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
    protected void setDefaultCapabilities(ProviderConfig providerCfg) {
        if (providerCfg.getCapabilities() == null) {
            providerCfg.setCapabilities(new HashMap<String, String>());
            providerCfg.getCapabilities().put(Config.PathOpenAIEmbeddings, "/bge_m3/embedding");
        }
    }

    @Override
    public byte[] transformResponseBody(ProxyExchangeContext ctx, String apiName, byte[] responseBody)
            throws TransformationException {
        
//        EmbeddingResp resp = JacksonUtils.jsonToObject(new String(responseBody), EmbeddingResp.class);
//        
//        List<Embedding> embeddings = new ArrayList<>();
//        for (float[] embedding : resp.dense()) {
//            Embedding _embedding = new Embedding(1, embedding, "embedding");
//            embeddings.add(_embedding);
//        };
//        
//        EmbeddingList<Embedding> embeddingResponse = new EmbeddingList<>("object", embeddings, "model", null);
//        return JacksonUtils.mustWriteValueAsBytes(embeddingResponse);
        return responseBody;
    }

    @Override
    public void transformRequestHeaders(ProxyExchangeContext ctx, String apiName) throws TransformationException {
        ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, this.getProviderConfig().getDomain());
    }
    
    @Override
    public void onRequestHeaders(ProxyExchangeContext cxt, String apiName)
            throws RequestHeadersHandleException {
        this.handleRequestHeaders(cxt, apiName);
    }

}
