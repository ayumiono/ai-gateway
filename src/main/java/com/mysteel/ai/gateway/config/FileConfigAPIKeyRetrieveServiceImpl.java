package com.mysteel.ai.gateway.config;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.mysteel.ai.gateway.config.APIKeyProvider.APIKeyAuthenticationException;
import com.mysteel.ai.gateway.model.APIKey;
import com.mysteel.ai.gateway.model.ErrorMessage;

import lombok.Data;
import reactor.core.publisher.Mono;

//@Configuration
@ConfigurationProperties(prefix = "app")
@Data
public class FileConfigAPIKeyRetrieveServiceImpl implements APIKeyRetrieveService {

    private Map<String/*secret key*/, APIKey> keys;
    
    @Override
    public Mono<APIKey> retrieve(String token) {
        return Mono.fromCallable(() -> {
            return keys.get(token);
        }).switchIfEmpty(Mono.error(new APIKeyAuthenticationException(ErrorMessage.MSG_INCORRECT_API_KEY)));
    }

}
