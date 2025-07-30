package com.mysteel.ai.gateway.extensions.guard;

import java.util.Optional;

import org.springframework.core.io.buffer.DataBuffer;

import com.fasterxml.jackson.databind.JsonNode;
import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.APIKey;
import com.mysteel.ai.gateway.model.ErrorMessage.BussinessException;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 检验是否具有权限,同时也保证捕获任何未处理异常，输出system error message
 * <p>
 * priority: DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER +1
 */
@Slf4j
public class Gatekeeper implements StreamAdvisor, CallAdvisor {
    
	@Override
	public String getName() {
		return "gatekeeper";
	}

	@Override
	public int getOrder() {
		return DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER + 1;
	}

	@Override
	public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
	    
	    log.debug("[{}] {} adviseCall invoked", exchangeContext.getRequestTrackId(), getName());
        
	    if (ArmoStrUtil.isBlank(exchangeContext.getString(ProxyExchangeContext.CTX_MODEL))) {
	        //从请求报文中获取model字段
	        Optional<JsonNode> modelNode = JacksonUtils.get(exchangeContext.getRequestBody(), "model");
	        if (!modelNode.isPresent()) {
	            //没有model参数，抛错
	            return Mono.error(BussinessException.MODEL_MISSING);
	        }
	        String model = modelNode.get().asText();
	        if (ArmoStrUtil.isBlank(model)) {
	            //没有model参数，抛错
                return Mono.error(BussinessException.MODEL_MISSING);
	        }
	        exchangeContext.setContext(ProxyExchangeContext.CTX_MODEL, model);
	    }
        
        //检查当前api key是否有权防问该模型
        APIKey apiKey = exchangeContext.getAPIKey();
        String model = exchangeContext.getString(ProxyExchangeContext.CTX_MODEL);
        
        if (!ArmoCollUtil.containsAny(apiKey.getRestriction().getModels(), model)) {
            //没有此model访问权限参数，断开处理链直接返回错误信息
            return Mono.error(BussinessException.INCORRECT_API_KEY);
        }
        return callAdvisorChain.nextCall(exchangeContext);
	}

	@Override
	public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext, StreamAdvisorChain streamAdvisorChain) {
	    
	    log.debug("{} adviseStream invoked", getName());
	    
	    if (ArmoStrUtil.isBlank(exchangeContext.getString(ProxyExchangeContext.CTX_MODEL))) {
            //从请求报文中获取model字段
            Optional<JsonNode> modelNode = JacksonUtils.get(exchangeContext.getRequestBody(), "model");
            if (!modelNode.isPresent()) {
                //没有model参数，抛错
                return Flux.error(BussinessException.MODEL_MISSING);
            }
            String model = modelNode.get().asText();
            if (ArmoStrUtil.isBlank(model)) {
                //没有model参数，抛错
                return Flux.error(BussinessException.MODEL_MISSING);
            }
            exchangeContext.setContext(ProxyExchangeContext.CTX_MODEL, model);
        }
        
        //检查当前api key是否有权防问该模型
        APIKey apiKey = exchangeContext.getAPIKey();
        String model = exchangeContext.getString(ProxyExchangeContext.CTX_MODEL);
        
        if (!ArmoCollUtil.containsAny(apiKey.getRestriction().getModels(), model)) {
            //没有此model访问权限参数，断开处理链直接返回错误信息
            return Flux.error(BussinessException.INCORRECT_API_KEY);
        }
        
        //如果没有，则断开处理链直接返回错误信息
        return streamAdvisorChain.nextStream(exchangeContext);
	}
}
