package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.StreamingEventHandleException;
import com.mysteel.ai.gateway.provider.openai.model.StreamEvent;

public interface StreamingEventHandler {
    
	public StreamEvent onStreamingEvent(ProxyExchangeContext cxt, String apiName, StreamEvent event) throws StreamingEventHandleException;

}
