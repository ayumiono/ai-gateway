package com.mysteel.ai.gateway.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import com.mysteel.ai.gateway.provider.Config.ProviderConfig;

import lombok.Getter;
import lombok.Setter;

@Configuration
@EnableConfigurationProperties
@ConfigurationProperties(prefix = "llms")
public class LLMs {
    
    @Getter
    @Setter
    private List<ProviderConfig> providers;
}
