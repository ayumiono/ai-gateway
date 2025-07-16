package com.mysteel.ai.gateway.provider.moonshot;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.ApiNameHandler;
import com.mysteel.ai.gateway.provider.Config;
import com.mysteel.ai.gateway.provider.Config.ProviderConfig;
import com.mysteel.ai.gateway.provider.LLMProvider;
import com.mysteel.ai.gateway.provider.RequestBodyHandler;
import com.mysteel.ai.gateway.provider.RequestHeadersHandler;
import com.mysteel.ai.gateway.provider.StreamingEventHandler;
import com.mysteel.ai.gateway.provider.TransformRequestHeadersHandler;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.StreamingEventHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.provider.openai.model.StreamEvent;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

public class MoonshotProvider extends LLMProvider implements RequestHeadersHandler, RequestBodyHandler, StreamingEventHandler, TransformRequestHeadersHandler, ApiNameHandler {

    public MoonshotProvider(ProviderConfig providerCfg) {
        super(providerCfg);
    }

    private static final String moonshotDomain = "api.moonshot.cn";
    
	@Override
	public String getProviderType() {
		return "moonshot";
	}
	
	@Override
    public String getApiName(String path) {
        if (ArmoCollUtil.isEmpty(this.getProviderConfig().getCapabilities())) {
            return path;
        } 
        return this.getProviderConfig().getCapabilities().get(path);
    }

    @Override
    public void transformRequestHeaders(ProxyExchangeContext ctx, String apiName) throws TransformationException {
        if (ArmoStrUtil.isBlank(this.getProviderConfig().getDomain())) {
            ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, moonshotDomain);
        } else {
            ctx.setContext(ProxyExchangeContext.CTX_LLM_PROVIDER_DOMAIN, this.getProviderConfig().getDomain());
        }
        ctx.replaceHttpRequestHeader("Authorization", "Bearer " + ctx.getAPITokenInUse());
        ctx.removeHttpRequestHeader("Content-Length");
    }

    @Override
    public StreamEvent onStreamingEvent(ProxyExchangeContext cxt, String apiName, StreamEvent event) throws StreamingEventHandleException {
        if (!ArmoStrUtil.equalsIgnoreCase(apiName, Config.PathOpenAIChatCompletions)) {
            return null;
        }
        //TODO
        return null;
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
    public void onRequestHeaders(ProxyExchangeContext cxt, String apiName)
            throws RequestHeadersHandleException {
        this.handleRequestHeaders(cxt, apiName);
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
