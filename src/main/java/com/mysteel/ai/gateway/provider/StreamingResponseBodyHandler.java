package com.mysteel.ai.gateway.provider;

import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.exceptions.StreamingResponseHandleException;

public interface StreamingResponseBodyHandler {
    
	public byte[] onStreamingResponseBody(ProxyExchangeContext ctx, String apiName, byte[] chunk, boolean isLastChunk) throws StreamingResponseHandleException;

}
