package com.mysteel.ai.gateway.model;

import java.util.Map;

import org.springframework.http.HttpStatus;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ErrorMessage(
        @JsonProperty("message") String message,
        @JsonProperty("type") String type,
        @JsonProperty("code") int code,
        @JsonProperty("param") Map<String, Object> param,
        @JsonProperty("object") Object object
        ) {
    
    public static final String MSG_NO_PROVIDER = "No LLM provider found";
    
    public static final String PARAM_MODEL_MISSING = "you must provide a model parameter.";
    
    public static final String MSG_ALL_PROVIDER_FAILED = "All LLM provider failed";
    
    public static final String MSG_TOKEN_QUOTA_LIMIT = "Token quota limit";
    
    public static final String MSG_TOKEN_RATE_LIMIT = "Token rate limit";
    
    public static final String MSG_INCORRECT_API_KEY = "Incorrect API key provided";
    
    public static final String MSG_TOO_MANY_REQUESTS = "Too Many Requests";
    
    public static final String MSG_SYSTEM_ERROR = "System error";
    
    public static final String TYPE_INTERNAL_SERVER_ERROR = "internal_server_error";
    
    public static final String TYPE_INVALID_REQUEST_ERROR = "invalid_request_error";
    
    public static final String TYPE_REQUEST_LIMIT = "request_limited";
    
    private ErrorMessage(String message, String type, int code) {
        this(message, type, code, null, "error");
    }
    
    public static final ErrorMessage SYSTEM_ERROR = new ErrorMessage(ErrorMessage.MSG_SYSTEM_ERROR, ErrorMessage.TYPE_INTERNAL_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR.value());
    public static final ErrorMessage ALL_PROVIDER_FAILED = new ErrorMessage(ErrorMessage.MSG_ALL_PROVIDER_FAILED, ErrorMessage.TYPE_INVALID_REQUEST_ERROR, HttpStatus.SERVICE_UNAVAILABLE.value());
    public static final ErrorMessage MODEL_MISSING = new ErrorMessage(ErrorMessage.PARAM_MODEL_MISSING, ErrorMessage.TYPE_INVALID_REQUEST_ERROR, HttpStatus.BAD_REQUEST.value());
    public static final ErrorMessage TOO_MANY_REQUEST = new ErrorMessage(ErrorMessage.MSG_TOO_MANY_REQUESTS, ErrorMessage.TYPE_REQUEST_LIMIT, HttpStatus.TOO_MANY_REQUESTS.value());
    public static final ErrorMessage INCORRECT_API_KEY = new ErrorMessage(ErrorMessage.MSG_INCORRECT_API_KEY, ErrorMessage.TYPE_INVALID_REQUEST_ERROR, HttpStatus.UNAUTHORIZED.value());
    public static final ErrorMessage PROVIDER_UNAVALIABLE_API_TOKEN = new ErrorMessage(ErrorMessage.MSG_INCORRECT_API_KEY, ErrorMessage.TYPE_INVALID_REQUEST_ERROR, HttpStatus.UNAUTHORIZED.value());
    
    public static class BussinessException extends Exception {
        
        public static final BussinessException SYSTEM_ERROR = new BussinessException(ErrorMessage.SYSTEM_ERROR);
        public static final BussinessException ALL_PROVIDER_FAILED = new BussinessException(ErrorMessage.ALL_PROVIDER_FAILED);
        public static final BussinessException MODEL_MISSING = new BussinessException(ErrorMessage.MODEL_MISSING);
        public static final BussinessException TOO_MANY_REQUEST = new BussinessException(ErrorMessage.TOO_MANY_REQUEST);
        public static final BussinessException INCORRECT_API_KEY = new BussinessException(ErrorMessage.INCORRECT_API_KEY);

        private static final long serialVersionUID = 1L;
        
        @Getter
        private ErrorMessage error;
        
        private BussinessException(ErrorMessage error) {
            super();
            this.error = error;
        }
        
    }
    
    public static void main(String[] args) {
        System.out.println(BussinessException.ALL_PROVIDER_FAILED);
    }
}
