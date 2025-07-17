package com.mysteel.ai.gateway.provider;

public interface ApiNameHandler {

	default String getApiName(String path) {
	    return path;
	}
	
}
