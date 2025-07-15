package com.mysteel.ai.gateway.provider.exceptions;

import lombok.Getter;

/**
 * 标识LLMProvider不可用（网络、apiKey过期、权限不足等原因，因参数不合法导致的访问失败不算）
 */
public class LLMProviderUnavailableException extends Exception implements Signal {

    private static final long serialVersionUID = 1L;
    
    public LLMProviderUnavailableException(String message) {
        super(message, null);
    }
    
    public LLMProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
    
    public static class ProtocolTransformationFail extends LLMProviderUnavailableException {

        private static final long serialVersionUID = 1L;

        public ProtocolTransformationFail(TransformationException cause) {
            super(cause.getMessage(), cause);
        }
        
    }
    
    public static class APITokenUnavailable extends LLMProviderUnavailableException {

        private static final long serialVersionUID = 1L;
        
        @Getter
        private int httpStatusCode;
        
        public APITokenUnavailable(int httpStatusCode) {
            super("请求失败，即将尝试切换provider apiToken后重试");
            this.httpStatusCode = httpStatusCode;
        }
        
    }

}
