package com.mysteel.ai.gateway.provider;

import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.LLMProviderUnavailableException;
import com.mysteel.ai.gateway.provider.exceptions.RequestBodyHandleException;
import com.mysteel.ai.gateway.provider.exceptions.RequestHeadersHandleException;
import com.mysteel.ai.gateway.provider.exceptions.StreamingResponseHandleException;
import com.mysteel.ai.gateway.provider.exceptions.TransformationException;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * priority: LOWEST_PRECEDENCE -1
 */
@Slf4j
public class ProtocolTransformAdvisor implements CallAdvisor, StreamAdvisor {
	
	@Override
	public String getName() {
		return "protocol_transform";
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE - 1;
	}
	
	private boolean responseHeaderTransformDone = false;

	@Override
	public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
	    
	    log.debug("[{}] {} adviseStream invoked", exchangeContext.getRequestTrackId(), getName());
	    
	    return Mono.just(exchangeContext).flatMapMany(ctx -> {
	        LLMProvider provider = exchangeContext.getActiveProvider();
	        
	        /*onHttpRequestHeader*/
	        try {
	            onHttpRequestHeader(exchangeContext);
	        } catch (TransformationException e) {
	            return Flux.error(e);
	        }
	        
	        /*onHttpRequestBody*/
	        try {
	            onHttpRequestBody(exchangeContext);
	        } catch (TransformationException e) {
	            return Flux.error(e);
	        }
	        
	        Flux<DataBuffer> response = streamAdvisorChain.nextStream(exchangeContext).doOnNext(dataBuffer -> {
	            if (!responseHeaderTransformDone) {
	                /*onHttpResponseHeaders*/
	                onHttpResponseHeaders(exchangeContext);
	                responseHeaderTransformDone = true;
	            }
	        });
	        
	        boolean needHandleStreamingBody = provider instanceof StreamingResponseBodyHandler || provider instanceof StreamingEventHandler;
	        if (!needHandleStreamingBody) {
	            exchangeContext.dontReadResponseBody();
	            return response;
	        } else {
	            return response.map(resp -> {
	                
	                boolean isLastChunk = false; //TODO
	                
	                byte[] chunk = new byte[resp.readableByteCount()];
	                resp.read(chunk);
	                DataBufferUtils.release(resp);
	                
	                /*onStreamingResponseBody*/
	                byte[] modifiedChunk = onStreamingResponseBody(exchangeContext, chunk, isLastChunk);
	                return exchangeContext.wrapper(modifiedChunk);
	            });
	        }
	    }).onErrorMap(throwable -> {
            if (throwable instanceof TransformationException) {
                return new LLMProviderUnavailableException.ProtocolTransformationFail((TransformationException) throwable);
            }
            return throwable;
        });
	}

	@Override
	public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
	    
	    log.debug("[{}] {} adviseCall invoked", exchangeContext.getRequestTrackId(), getName());
	    
	    return Mono.just(exchangeContext).flatMap(ctx -> {
	        LLMProvider provider = exchangeContext.getActiveProvider();
	        
	        /*onHttpRequestHeader*/
	        try {
	            onHttpRequestHeader(exchangeContext);
	        } catch (TransformationException e) {
	            return Mono.error(e);
	        }
	        
	        /*onHttpRequestBody*/
	        try {
	            onHttpRequestBody(exchangeContext);
	        } catch (TransformationException e) {
	            return Mono.error(e);
	        }
	        
	        return callAdvisorChain.nextCall(exchangeContext).flatMap(response -> {
	            if (!responseHeaderTransformDone) {
	                /*onHttpResponseHeaders*/
	                onHttpResponseHeaders(exchangeContext);
	                responseHeaderTransformDone = true;
	            }
	            
	            boolean needHandleBody = provider instanceof TransformResponseBodyHandler;
	            if (!needHandleBody) {
	                return Mono.just(response);
	            } 
	            byte[] body = new byte[response.readableByteCount()];
	            response.read(body);
	            DataBufferUtils.release(response);
	            
	            try {
	                /*onHttpResponseBody*/
	                byte[] modifiedBody = onHttpResponseBody(exchangeContext, body);
	                return Mono.just(exchangeContext.wrapper(modifiedBody));
	            } catch (TransformationException e) {
	                return Mono.error(e);
	            }
	        });
	    }).onErrorMap(throwable -> {
            if (throwable instanceof TransformationException) {
                return new LLMProviderUnavailableException.ProtocolTransformationFail((TransformationException) throwable);
            }
            return throwable;
        });
	}
	
	private byte[] normalizeOpenAiRequestBody(ProxyExchangeContext ctx, byte[] body) {
	    if (ctx.isStream()) {
	        // Default setting include_usage. 只在支持openai协议下有效
	        return JacksonUtils.addStreamOptions(body);
	    }
	    return body;
	}

	private void onHttpRequestHeader(ProxyExchangeContext ctx) throws TransformationException {
	    LLMProvider activeProvider = ctx.getActiveProvider();
        if (activeProvider == null ) {
            log.warn("[{}] 没有找到llm provider，退出处理", ctx.getRequestTrackId());
            return;
        }
        
        log.debug("[onHttpRequestHeader] [{}] provider={}", ctx.getRequestTrackId(), activeProvider.id());
	    String apiName = ctx.getString(ProxyExchangeContext.CTX_ORIGINAL_API_PATH);
	    apiName = ((ApiNameHandler) activeProvider).getApiName(apiName);
        if (ArmoStrUtil.isBlank(apiName)) {
            throw new TransformationException("unsupported path:" + apiName);
        }
        log.debug("[onHttpRequestHeader] [{}] provider={} apiNameInUse={}", ctx.getRequestTrackId(), activeProvider.id(), apiName);
        ctx.setContext(ProxyExchangeContext.CTX_API_NAME, apiName);
        
        //移除Accept-Encoding请求头，防止LLM进行HTTP压缩，确保advisor对响应的正确处理
        ctx.removeHttpRequestHeader("Accept-Encoding");
        //apifox模拟客户端访问时会带上host=localhost:8080，导致报404，这里统一去除
        ctx.removeHttpRequestHeader("host");
        
        if (activeProvider instanceof RequestHeadersHandler) {
            //make sure apiToken already set in ProviderSelectorAdvisor
            try {
                ((RequestHeadersHandler) activeProvider).onRequestHeaders(ctx, ctx.getString(ProxyExchangeContext.CTX_ORIGINAL_API_PATH));
            } catch (RequestHeadersHandleException e) {
                throw new TransformationException("transform request header failed", e);
            }
            //协议转换会使content-length变化，所以移除掉Content-Length
            ctx.removeHttpRequestHeader("Content-Length");
        }
	}
	
	private void onHttpRequestBody(ProxyExchangeContext ctx) throws TransformationException {
	    LLMProvider activeProvider = ctx.getActiveProvider();
        if (activeProvider == null ) {
            log.warn("[{}] 没有找到llm provider，退出处理", ctx.getRequestTrackId());
            return;
        }
        String apiName = ctx.getString(ProxyExchangeContext.CTX_ORIGINAL_API_PATH);
        
        log.debug("[onHttpRequestBody] [{}] provider={}", ctx.getRequestTrackId(), activeProvider.id());
	    if (activeProvider instanceof RequestBodyHandler) {
            RequestBodyHandler handler = (RequestBodyHandler) activeProvider;
            
            byte[] body = ctx.getRequestBody();
            try {
                byte[] newBody = activeProvider.getProviderConfig().replaceByCustomSettings(body);
//                if (activeProvider.getProviderConfig().isOpenAIProtocol()) {
//                    newBody = normalizeOpenAiRequestBody(ctx, newBody);
//                }
                body = newBody;
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
            
            log.debug("[onHttpRequestBody] [{}] newBody={}", ctx.getRequestTrackId(), new String(body));
            try {
                handler.onRequestBody(ctx, body, apiName);
            } catch (RequestBodyHandleException e) {
                throw new TransformationException("transform request body failed", e);
            }
        }
	}
	
	private void onHttpResponseHeaders(ProxyExchangeContext ctx) {
	    LLMProvider activeProvider = ctx.getActiveProvider();
        if (activeProvider == null ) {
            log.warn("[{}] 没有找到llm provider，退出处理", ctx.getRequestTrackId());
            return;
        }
        
        //onRequestFailed TODO
        
        log.debug("[onHttpResponseHeaders] [{}] provider={}", ctx.getRequestTrackId(), activeProvider.id());
	    HttpHeaders headers =  ctx.getOriginalResponseHeaders();
        if (activeProvider instanceof TransformResponseHeadersHandler) {
            try {
                ((TransformResponseHeadersHandler) activeProvider).transformResponseHeaders(ctx, headers);
            } catch (TransformationException e) {
                log.error(e.getMessage(), e);
            }
        } else {
            activeProvider.defaultTransformResponseHeaders(ctx, headers);
        }
        ctx.writeResponseHeaders();
	}
	
	/**
	 * 与 {@link #onHttpResponseBody()} 互斥
	 * @deprecated 还需要将从DataBuffer中拆包出SSE报文，这个才能作为chunk参数
	 * {@link #adviseStream}调用该方法
	 */
	private byte[] onStreamingResponseBody(ProxyExchangeContext ctx, byte[] chunk, boolean isLastChunk) {
	    LLMProvider activeProvider = ctx.getActiveProvider();
	    if (activeProvider == null ) {
	        log.warn("[{}] 没有找到llm provider，退出处理", ctx.getRequestTrackId());
	        return chunk;
	    }
	    
	    String apiName = ctx.getString(ProxyExchangeContext.CTX_ORIGINAL_API_PATH);
	    if (activeProvider instanceof StreamingResponseBodyHandler) {
	        StreamingResponseBodyHandler handler = (StreamingResponseBodyHandler) activeProvider;
	        try {
                byte[] modifiedChunk = handler.onStreamingResponseBody(ctx, apiName, chunk, isLastChunk);
                log.debug("[onStreamingResponseBody] [{}] provider={}", ctx.getRequestTrackId(), activeProvider.id());
                return modifiedChunk;
	        } catch (StreamingResponseHandleException e) {
                log.error(e.getMessage(), e);
                return chunk;
            }
        }
        
        if (activeProvider instanceof StreamingEventHandler) {
            StreamingEventHandler handler = (StreamingEventHandler) activeProvider;
            //TODO
        }
        return chunk;
	}
	
	/**
	 * 与 {@link #onStreamingResponseBody()} 互斥
	 * {@link #adviseCall(ProxyExchangeContext, CallAdvisorChain)} 调用该方法
	 */
	private byte[] onHttpResponseBody(ProxyExchangeContext ctx, byte[] body) throws TransformationException {
	    LLMProvider activeProvider = ctx.getActiveProvider();
        if (activeProvider == null ) {
            log.warn("[{}] 没有找到llm provider，退出处理", ctx.getRequestTrackId());
            return body;
        }
        String apiName = ctx.getString(ProxyExchangeContext.CTX_ORIGINAL_API_PATH);
        
        log.debug("[onHttpResponseBody] [{}] provider={}", ctx.getRequestTrackId(), activeProvider.id());
        if (activeProvider instanceof TransformResponseBodyHandler) {
            TransformResponseBodyHandler handler = (TransformResponseBodyHandler) activeProvider;
            byte[] newBody = handler.transformResponseBody(ctx, apiName, body);
            return newBody;
        }
        return body;
	}
}
