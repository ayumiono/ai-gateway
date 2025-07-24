package com.mysteel.ai.gateway.advisor;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.core.OrderComparator;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

import com.mysteel.ai.gateway.advisor.api.Advisor;
import com.mysteel.ai.gateway.advisor.api.BaseAdvisorChain;
import com.mysteel.ai.gateway.advisor.api.CallAdvisor;
import com.mysteel.ai.gateway.advisor.api.StreamAdvisor;
import com.mysteel.ai.gateway.advisor.observation.AdvisorObservationContext;
import com.mysteel.ai.gateway.advisor.observation.AdvisorObservationConvention;
import com.mysteel.ai.gateway.advisor.observation.AdvisorObservationDocumentation;
import com.mysteel.ai.gateway.advisor.observation.DefaultAdvisorObservationConvention;
import com.mysteel.ai.gateway.model.ProxyExchangeContext;
import com.mysteel.armoury.component.commons.core.utils.ArmoObjectUtil;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * @see org.springframework.ai.chat.client.advisor.DefaultAroundAdvisorChain
 */
public class DefaultAroundAdvisorChain implements BaseAdvisorChain {
    
    public static final AdvisorObservationConvention DEFAULT_OBSERVATION_CONVENTION = new DefaultAdvisorObservationConvention();
	
	private final List<CallAdvisor> originalCallAdvisors;

	private final List<StreamAdvisor> originalStreamAdvisors;

	private final Deque<CallAdvisor> callAdvisors;

	private final Deque<StreamAdvisor> streamAdvisors;
	
	private final Deque<CallAdvisor> callAdvisorsReverseHistory;

    private final Deque<StreamAdvisor> streamAdvisorsReverseHistory;
	
	private final ObservationRegistry observationRegistry;
	
	DefaultAroundAdvisorChain(ObservationRegistry observationRegistry,
			Deque<CallAdvisor> callAdvisors, Deque<StreamAdvisor> streamAdvisors) {

		Assert.notNull(observationRegistry, "the observationRegistry must be non-null");
		Assert.notNull(callAdvisors, "the callAdvisors must be non-null");
		Assert.notNull(streamAdvisors, "the streamAdvisors must be non-null");

		this.observationRegistry = observationRegistry;
		this.callAdvisors = callAdvisors;
		this.streamAdvisors = streamAdvisors;
		
		this.callAdvisorsReverseHistory = new ConcurrentLinkedDeque<>();
		this.streamAdvisorsReverseHistory = new ConcurrentLinkedDeque<>();
		
		this.originalCallAdvisors = List.copyOf(callAdvisors);
		this.originalStreamAdvisors = List.copyOf(streamAdvisors);
	}
	
	@Override
	public Flux<DataBuffer> nextStream(ProxyExchangeContext exchangeContext) {
		return Flux.deferContextual(contextView -> {
			if (this.streamAdvisors.isEmpty()) {
				return Flux.error(new IllegalStateException("No StreamAdvisors available to execute"));
			}

			var advisor = this.streamAdvisors.pop();
			this.streamAdvisorsReverseHistory.push(advisor);
			
			AdvisorObservationContext observationContext = AdvisorObservationContext.builder()
	                .advisorName(advisor.getName())
	                .order(advisor.getOrder())
	                .build();

			var observation = AdvisorObservationDocumentation.AI_ADVISOR.observation(null,
                    DEFAULT_OBSERVATION_CONVENTION, () -> observationContext, this.observationRegistry);

            observation.parentObservation(contextView.getOrDefault(ObservationThreadLocalAccessor.KEY, null)).start();
			
            return Flux.defer(() -> advisor.adviseStream(exchangeContext, this)
                    .doOnError(observation::error)
                    .doFinally(s -> observation.stop())
                    .contextWrite(ctx -> ctx.put(ObservationThreadLocalAccessor.KEY, observation)));
		});
	}

	@Override
	public List<StreamAdvisor> getStreamAdvisors() {
		return this.originalStreamAdvisors;
	}

	@Override
	public Mono<DataBuffer> nextCall(ProxyExchangeContext exchangeContext) {
		Assert.notNull(exchangeContext, "the originalRequestBody cannot be null");

		if (this.callAdvisors.isEmpty()) {
			throw new IllegalStateException("No CallAdvisors available to execute");
		}
		
		var advisor = this.callAdvisors.pop();
		this.callAdvisorsReverseHistory.push(advisor);
		
		var observationContext = AdvisorObservationContext.builder()
	            .advisorName(advisor.getName())
	            .order(advisor.getOrder())
	            .build();
		
		return AdvisorObservationDocumentation.AI_ADVISOR
	            .observation(null, DEFAULT_OBSERVATION_CONVENTION, () -> observationContext, this.observationRegistry)
	            .observe(() -> advisor.adviseCall(exchangeContext, this));
	}

	@Override
	public List<CallAdvisor> getCallAdvisors() {
		return this.originalCallAdvisors;
	}
	
	public static class Builder {

		private final ObservationRegistry observationRegistry;

		private final Deque<CallAdvisor> callAdvisors;

		private final Deque<StreamAdvisor> streamAdvisors;

		public Builder(ObservationRegistry observationRegistry) {
			this.observationRegistry = observationRegistry;
			this.callAdvisors = new ConcurrentLinkedDeque<>();
			this.streamAdvisors = new ConcurrentLinkedDeque<>();
		}

		public Builder push(Advisor advisor) {
			Assert.notNull(advisor, "the advisor must be non-null");
			return this.pushAll(List.of(advisor));
		}

		public Builder pushAll(List<? extends Advisor> advisors) {
			Assert.notNull(advisors, "the advisors must be non-null");
			Assert.noNullElements(advisors, "the advisors must not contain null elements");
			if (!CollectionUtils.isEmpty(advisors)) {
				List<CallAdvisor> callAroundAdvisorList = advisors.stream()
					.filter(a -> a instanceof CallAdvisor)
					.map(a -> (CallAdvisor) a)
					.toList();

				if (!CollectionUtils.isEmpty(callAroundAdvisorList)) {
					callAroundAdvisorList.forEach(this.callAdvisors::push);
				}

				List<StreamAdvisor> streamAroundAdvisorList = advisors.stream()
					.filter(a -> a instanceof StreamAdvisor)
					.map(a -> (StreamAdvisor) a)
					.toList();

				if (!CollectionUtils.isEmpty(streamAroundAdvisorList)) {
					streamAroundAdvisorList.forEach(this.streamAdvisors::push);
				}

				this.reOrder();
			}
			return this;
		}

		/**
		 * (Re)orders the advisors in priority order based on their Ordered attribute.
		 */
		private void reOrder() {
			ArrayList<CallAdvisor> callAdvisors = new ArrayList<>(this.callAdvisors);
			OrderComparator.sort(callAdvisors);
			this.callAdvisors.clear();
			callAdvisors.forEach(this.callAdvisors::addLast);

			ArrayList<StreamAdvisor> streamAdvisors = new ArrayList<>(this.streamAdvisors);
			OrderComparator.sort(streamAdvisors);
			this.streamAdvisors.clear();
			streamAdvisors.forEach(this.streamAdvisors::addLast);
		}

		public DefaultAroundAdvisorChain build() {
			return new DefaultAroundAdvisorChain(this.observationRegistry, this.callAdvisors,
					this.streamAdvisors);
		}

	}

    @Override
    public void rechainAfter(CallAdvisor advisor) {
        for(;;) {
            //最后执行的advisor在栈顶
            var element = this.callAdvisorsReverseHistory.pop();
            this.callAdvisors.push(element);
            if (ArmoObjectUtil.nullSafeEquals(advisor, element)) {
                break;
            }
        }
    }

    @Override
    public void rechainAfter(StreamAdvisor advisor) {
        for(;;) {
            //最后执行的advisor在栈顶
            var element = this.streamAdvisorsReverseHistory.pop();
            this.streamAdvisors.push(element);
            if (ArmoObjectUtil.nullSafeEquals(advisor, element)) {
                break;
            }
        }
    }

}
