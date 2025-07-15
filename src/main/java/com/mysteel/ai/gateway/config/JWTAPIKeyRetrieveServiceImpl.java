package com.mysteel.ai.gateway.config;

import java.io.IOException;
import java.text.ParseException;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import com.mysteel.ai.gateway.config.APIKeyProvider.APIKeyAuthenticationException;
import com.mysteel.ai.gateway.model.APIKey;
import com.mysteel.ai.gateway.model.APIKey.Restriction;
import com.mysteel.ai.gateway.utils.JacksonUtils;
import com.mysteel.armoury.component.commons.core.collection.ArmoCollUtil;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;

import reactor.core.publisher.Mono;

@Component
public class JWTAPIKeyRetrieveServiceImpl implements APIKeyRetrieveService, InitializingBean {

    @Value("${auth.jwt.secretKey}")
    private String secretKey;

    private JWSVerifier verifier;

    @Override
    public Mono<APIKey> retrieve(String token) {
        try {
            JWSObject jwsObject = JWSObject.parse(token);
            if (!jwsObject.verify(verifier)) {
                throw new APIKeyAuthenticationException("illeagle token");
            }
            APIKey apiKey = JacksonUtils.OBJECT_MAPPER.readValue(jwsObject.getPayload().toBytes(), APIKey.class);
            return Mono.just(apiKey);
        } catch (ParseException | JOSEException | IOException e) {
            throw new APIKeyAuthenticationException("illeagle token");
        }
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        Assert.notNull(this.secretKey, "the jwt secret must be non-null");
        verifier = new MACVerifier(secretKey.getBytes());
    }

    public static void main(String[] args) throws JOSEException {
        JWSSigner signer = new MACSigner("LWRIgp5jES4OJ0YjY3X1rd3qMn9apNIW".getBytes());

        APIKey apiKey = new APIKey();
        apiKey.setName("小钢");
        Restriction restriction = new Restriction();
        restriction.setModels(ArmoCollUtil.newArrayList(
                "deepseek-r1", 
                "deepseek-v3",
                "qwen-max",
                "qwen-plus", 
                "qwen-turbo",
                "moonshot",
                "qwen-32b", 
                "qwen2half-32b-chat-sft", 
                "qwen3-235b-a22b", 
                "qwen2.5-72B-instruct"));
        restriction.setConcurrent(1);
        apiKey.setRestriction(restriction);

        // 创建JWS头，设置签名算法和类型
        JWSHeader jwsHeader = new JWSHeader.Builder(JWSAlgorithm.HS256).type(JOSEObjectType.JWT).build();
        // 将负载信息封装到Payload中
        Payload payload = new Payload(JacksonUtils.mustWriteValueAsBytes(apiKey));
        // 封装header和payload到JWS对象
        JWSObject jwsObject = new JWSObject(jwsHeader, payload);
        // 签名
        jwsObject.sign(signer);
        System.out.println(jwsObject.serialize());
    }
}
