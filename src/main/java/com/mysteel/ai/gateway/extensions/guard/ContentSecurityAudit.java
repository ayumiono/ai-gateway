package com.mysteel.ai.gateway.extensions.guard;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.CallAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisorChain;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.ai.gateway.provider.openai.model.ChatCompletionRequest;
import com.mysteel.ai.gateway.utils.JacksonUtils;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Slf4j
public class ContentSecurityAudit implements StreamAdvisor, CallAdvisor {

    private static final String DEFAULT_FAILURE_RESPONSE = "I'm unable to respond to that due to sensitive content. Could we rephrase or discuss something else?";

    private static final int DEFAULT_ORDER = 0;

    private final String failureResponse;

    private final List<String> sensitiveWords;

    private final int order;

    public ContentSecurityAudit(List<String> sensitiveWords) {
        this(sensitiveWords, DEFAULT_FAILURE_RESPONSE, DEFAULT_ORDER);
    }

    public ContentSecurityAudit(List<String> sensitiveWords, String failureResponse, int order) {
        Assert.notNull(sensitiveWords, "Sensitive words must not be null!");
        Assert.notNull(failureResponse, "Failure response must not be null!");
        this.sensitiveWords = sensitiveWords;
        this.failureResponse = failureResponse;
        this.order = order;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getName() {
        return this.getClass().getSimpleName();
    }

    @Override
    public Mono<DataBuffer> adviseCall(ProxyExchangeContext exchangeContext, CallAdvisorChain callAdvisorChain) {
        if (CollectionUtils.isEmpty(this.sensitiveWords)) {
            return callAdvisorChain.nextCall(exchangeContext);
        }
        try {
            ChatCompletionRequest request = JacksonUtils.OBJECT_MAPPER.readValue(exchangeContext.getRequestBody(), ChatCompletionRequest.class);
            if (this.sensitiveWords.stream().anyMatch(w -> request.getContents().contains(w))) {
                return Mono.just(createFailureResponse(exchangeContext));
            }
        } catch (IOException e) {
            log.error(e.getMessage(), e);
        }
        return callAdvisorChain.nextCall(exchangeContext);
    }

    @Override
    public Flux<DataBuffer> adviseStream(ProxyExchangeContext exchangeContext,
            StreamAdvisorChain streamAdvisorChain) {
        if (CollectionUtils.isEmpty(this.sensitiveWords)) {
            return streamAdvisorChain.nextStream(exchangeContext);
        }
        try {
            ChatCompletionRequest request = JacksonUtils.OBJECT_MAPPER.readValue(exchangeContext.getRequestBody(), ChatCompletionRequest.class);
            if (this.sensitiveWords.stream().anyMatch(w -> request.getContents().contains(w))) {
                return Flux.just(createFailureResponse(exchangeContext));
            }
        } catch (IOException e) {
            log.error(e.getMessage(), e);
        }
        return streamAdvisorChain.nextStream(exchangeContext);
    }

    private DataBuffer createFailureResponse(ProxyExchangeContext exchangeContext) {
        return null;
    }

    @Override
    public int getOrder() {
        return this.order;
    }

    public static final class Builder {

        private List<String> sensitiveWords;

        private String failureResponse = DEFAULT_FAILURE_RESPONSE;

        private int order = DEFAULT_ORDER;

        private Builder() {
        }

        public Builder sensitiveWords(List<String> sensitiveWords) {
            this.sensitiveWords = sensitiveWords;
            return this;
        }

        public Builder failureResponse(String failureResponse) {
            this.failureResponse = failureResponse;
            return this;
        }

        public Builder order(int order) {
            this.order = order;
            return this;
        }

        public ContentSecurityAudit build() {
            return new ContentSecurityAudit(this.sensitiveWords, this.failureResponse, this.order);
        }

    }

}
