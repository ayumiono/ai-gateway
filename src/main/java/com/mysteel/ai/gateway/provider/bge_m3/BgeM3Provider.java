package com.mysteel.ai.gateway.provider.bge_m3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.Config;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.RequestBodyHandler;
import com.mysteel.ai.gateway.provider.RequestHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformRequestBodyHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformResponseBodyHandler;
import com.mysteel.ai.gateway.provider.bge_m3.model.EmbeddingReq;
import com.mysteel.ai.gateway.provider.bge_m3.model.EmbeddingResp;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.provider.openai.model.Embedding;
import com.mysteel.ai.gateway.provider.openai.model.EmbeddingList;
import com.mysteel.ai.gateway.provider.openai.model.EmbeddingRequest;
import com.mysteel.ai.gateway.provider.openai.model.Usage;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

public class BgeM3Provider extends LLMProvider implements RequestHeadersHandler, RequestBodyHandler, TransformRequestBodyHeadersHandler, TransformResponseBodyHandler {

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
            providerCfg.getCapabilities().put(Config.PathBgeM3Embeddings, "/bge_m3/embedding");
        }
    }

    @Override
    public byte[] transformResponseBody(ProxyExchangeContext ctx, String apiName, byte[] responseBody)
            throws TransformationException {
        //非兼容模式
        if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathBgeM3Embeddings)) {
            return responseBody;
        } else {//兼容模式
            EmbeddingResp resp = JacksonUtils.jsonToObject(new String(responseBody), EmbeddingResp.class);
            if (resp.code() != 200) {
                throw new TransformationException("bge-m3 bad reponse code:" + resp.code());
            }
            if (resp.data() == null || ArmoCollUtil.isEmpty(resp.data().dense())) {
                throw new TransformationException("bge-m3 bad response");
            }
            List<Embedding> embeddings = new ArrayList<>();
            for (int i = 0; i < resp.data().dense().size(); i++) {
                double[] embedding = resp.data().dense().get(i);
                Embedding _embedding = new Embedding(i, embedding, "embedding");
                embeddings.add(_embedding);
            }
            Usage emptyUsage = new Usage(0, 0, 0);
            EmbeddingList<Embedding> embeddingResponse = new EmbeddingList<>("object", embeddings, ctx.getString(ProxyExchangeContext.CTX_MODEL_USED), emptyUsage);
            return JacksonUtils.mustWriteValueAsBytes(embeddingResponse);
        }
    }

    @Override
    public void onRequestHeaders(ProxyExchangeContext cxt, String apiName)
            throws RequestHeadersHandleException {
        this.handleRequestHeaders(cxt, apiName);
    }

    @SuppressWarnings("unchecked")
    @Override
    public byte[] transformRequestBodyHeaders(ProxyExchangeContext ctx, String apiName, byte[] body,
            HttpHeaders originalRequestHeaders) throws TransformationException {
        ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, this.getProviderConfig().getDomain());
        //非兼容模式
        if (ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathBgeM3Embeddings)) {
            return body;
        } else { //兼容模式
            EmbeddingRequest<List<String>> openaiReq = JacksonUtils.jsonToObject(new String(body), EmbeddingRequest.class);
            String modelInUse = getMappedModel(openaiReq.model());
            ctx.setContext(ProxyExchangeContext.CTX_MODEL_USED, modelInUse);
            
            //兼容openai，只返回稠密向量
            EmbeddingReq req = new EmbeddingReq(openaiReq.input(), true, false, false);
            return JacksonUtils.mustWriteValueAsBytes(req);
        }
    }

}
