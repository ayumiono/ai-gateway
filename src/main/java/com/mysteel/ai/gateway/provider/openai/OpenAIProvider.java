package com.mysteel.ai.gateway.provider.openai;

import java.net.URI;
import java.util.HashMap;

import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.Config;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.RequestBodyHandler;
import com.mysteel.ai.gateway.provider.RequestHeadersHandler;
import com.mysteel.ai.gateway.provider.TransformRequestHeadersHandler;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

public class OpenAIProvider extends LLMProvider implements TransformRequestHeadersHandler, RequestHeadersHandler, RequestBodyHandler {

	public OpenAIProvider(ProviderConfig providerCfg) {
        super(providerCfg);
    }

    @Override
	public String getProviderType() {
		return "openai";
	}
    
    @Override
    public void transformRequestHeaders(ProxyExchangeContext ctx, String apiName) throws TransformationException {
        ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, this.getProviderConfig().getDomain());
        if (!ArmoStrUtil.isBlank(ctx.getAPITokenInUse())) {
            ctx.replaceHttpRequestHeader("Authorization", "Bearer " + ctx.getAPITokenInUse());
        }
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

    @Override
    public void onRequestHeaders(ProxyExchangeContext cxt, String apiName) throws RequestHeadersHandleException {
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
    protected void setDefaultCapabilities(ProviderConfig providerCfg) {
        if (providerCfg.getCapabilities() == null) {
            providerCfg.setCapabilities(new HashMap<>());
            providerCfg.getCapabilities().put(Config.PathOpenAIChatCompletions, "/v1/chat/completions");
            providerCfg.getCapabilities().put(Config.PathOpenAIEmbeddings, "/v1/embeddings");
        }
    }
}
