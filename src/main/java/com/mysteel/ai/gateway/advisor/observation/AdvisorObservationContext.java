package com.mysteel.ai.gateway.advisor.observation;

import org.springframework.util.Assert;

import io.micrometer.observation.Observation;

public class AdvisorObservationContext extends Observation.Context {

    private final String advisorName;

    private final int order;

    AdvisorObservationContext(String advisorName, int order) {
        Assert.hasText(advisorName, "advisorName cannot be null or empty");

        this.advisorName = advisorName;
        this.order = order;
    }

    /**
     * Create a new {@link Builder} instance.
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    public String getAdvisorName() {
        return this.advisorName;
    }

    public int getOrder() {
        return this.order;
    }

    /**
     * Builder for {@link AdvisorObservationContext}.
     */
    public static final class Builder {

        private String advisorName;


        private int order = 0;

        private Builder() {
        }

        public Builder advisorName(String advisorName) {
            this.advisorName = advisorName;
            return this;
        }

        public Builder order(int order) {
            this.order = order;
            return this;
        }

        public AdvisorObservationContext build() {
            return new AdvisorObservationContext(this.advisorName, this.order);
        }

    }
    
}
