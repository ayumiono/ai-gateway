package com.mysteel.ai.gateway.provider;

import java.util.List;
import java.util.Map;

import com.mysteel.armoury.component.commons.core.utils.ArmoStrUtil;

import lombok.Data;

@Data
public class Config {
    
    public static String PathOpenAICompletions = "/v1/completions";
    public static String PathOpenAIChatCompletions = "/v1/chat/completions";
    public static String PathOpenAIEmbeddings = "/v1/embeddings";
    
    public static String PathBgeM3Embeddings = "/bge-m3/embeddings";
    
    private Map<String, ProviderConfig[]> llmProviders;

    @Data
    public static class ProviderConfig {
        
        public static String protocolOpenAI = "openai";
        public static String protocolOriginal = "original";
        
        
        //AI服务提供商标识
        private String id;
        
        //AI服务提供商类型，用于生成对应类型的LLMProvider实例
        private String type; 
        
        //在请求AI服务时用于认证的API Token列表。不同的AI服务提供商可能有不同的名称。部分供应商只支持配置一个API Token（如Azure OpenAI）。
        private List<String> apiTokens;
        
        //请求AI服务的超时时间，单位为毫秒。默认值为120000，即2分钟。此项配置目前仅用于获取上下文信息，并不影响实际转发大模型请求。
        private int timeout;
        
        //当 apiToken 不可用时移出 apiTokens 列表，对移除的 apiToken 进行健康检查，当重新可用后加回 apiTokens 列表
        private Failover failover = new Failover();
        
        //对失败的请求立即进行重试
        private RetryOnFailure retryOnFailure = new RetryOnFailure();
        
        //仅适用于通义千问，启用通义千问兼容模式后，将调用千问的兼容模式接口，同时对请求/响应不做修改。
        private boolean qwenEnableCompatible;
        
        //用于将请求中的模型名称映射为目标AI服务商支持的模型名称。支持通过“*”来配置全局映射
        private Map<String/*厂商真实model*/, String/*请求中的model*/> modelMapping;
        
        //通过本插件对外提供的AI服务接口协议。默认值为“openai”，即OpenAI的接口协议。如需保留原有接口协议，可配置为“original"
        private String protocol = "openai";
        
        //用于填充或者覆盖大模型调用时的参数
        private List<CustomSettings> customSettings;
        
        //开放的ai能力和urlpath映射，例如： {"openai/v1/chatcompletions": "/v1/chat/completions"}
        private Map<String, String> capabilities;
        public Map<String, String> getCapabilities() {
            return this.capabilities;
        }
        
        private String schema = "https";
        
        private String domain;
        
        //provider id 并发上限
        private int concurrentCapability;
        
        //provider id 转发优先级
        private int priority;
        
        public boolean isOriginal() {
            return ArmoStrUtil.equals(this.protocol, protocolOriginal, true);
        }
        
        public boolean isOpenAIProtocol() {
            return ArmoStrUtil.equals(this.protocol, protocolOpenAI, true);
        }
        
        public byte[] replaceByCustomSettings(byte[] body) throws Exception {
            return body; //TODO
        }
        
        @Data
        public static class Failover {
            
            //是否启用 apiToken 的 failover 机制
            private boolean enabled;
            
            //触发 failover 连续请求失败的阈值
            private int failureThreshold;
            
            //健康检测的成功阈值
            private int successThreshold;
            
            //健康检测的间隔时间，单位毫秒
            private int healthCheckInterval;
            
            //健康检测的超时时间，单位毫秒
            private int healthCheckTimeout;
            
            //健康检测使用的模型
            private String healthCheckModel;
            
            //需要进行 failover 的原始请求的状态码，支持正则表达式匹配
            private String[] failoverOnStatus = new String[] {"4.*"};
        }
    }
    
    @Data
    public static class RetryOnFailure {
        
        //是否启用请求重试
        private boolean enabled;
        
        //重试次数
        private int maxRetries;
        
        //需要进行重试的原始请求的状态码，支持正则表达式匹配
        private String[] retryOnStatus = new String[] {"5.*"}; 
        
    }
    
    @Data
    public static class CustomSettings {
        
        //想要设置的参数的名称，例如max_tokens
        private String name;
        
        //想要设置的参数的值，例如0
        private String value;
        
        //参数设置的模式，可以设置为"auto"或者"raw"，如果为"auto"则会根据 /plugins/wasm-go/extensions/ai-proxy/README.md中关于custom-setting部分的表格自动按照协议对参数名做改写，如果为"raw"则不会有任何改写和限制检查
        private String mode;
        
        //如果为false则只在用户没有设置这个参数时填充参数，否则会直接覆盖用户原有的参数设置
        private boolean overwrite;
    }
    
}
