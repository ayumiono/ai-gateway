package com.mysteel.ai.gateway.advisor.observation;

import org.springframework.ai.observation.conventions.AiObservationAttributes;

import io.micrometer.common.docs.KeyName;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationConvention;
import io.micrometer.observation.docs.ObservationDocumentation;

public enum AdvisorObservationDocumentation implements ObservationDocumentation {

    /**
     * AI Advisor observations
     */
    AI_ADVISOR {
        @Override
        public Class<? extends ObservationConvention<? extends Observation.Context>> getDefaultConvention() {
            return DefaultAdvisorObservationConvention.class;
        }

        @Override
        public KeyName[] getLowCardinalityKeyNames() {
            return LowCardinalityKeyNames.values();
        }

        @Override
        public KeyName[] getHighCardinalityKeyNames() {
            return HighCardinalityKeyNames.values();
        }

    };

    /**
     * Low cardinality key names.
     */
    public enum LowCardinalityKeyNames implements KeyName {

        /**
         * The name of the operation being performed.
         */
        AI_OPERATION_TYPE {
            @Override
            public String asString() {
                return AiObservationAttributes.AI_OPERATION_TYPE.value();
            }
        },

        /**
         * The model provider as identified by the client instrumentation.
         */
        AI_PROVIDER {
            @Override
            public String asString() {
                return AiObservationAttributes.AI_PROVIDER.value();
            }
        },

        /**
         * Spring AI kind.
         */
        SPRING_AI_KIND {
            @Override
            public String asString() {
                return "spring.ai.kind";
            }
        },

        /**
         * Advisor name.
         */
        ADVISOR_NAME {
            @Override
            public String asString() {
                return "spring.ai.advisor.name";
            }
        },

    }

    /**
     * High cardinality key names.
     */
    public enum HighCardinalityKeyNames implements KeyName {

        /**
         * Advisor order in the advisor chain.
         */
        ADVISOR_ORDER {
            @Override
            public String asString() {
                return "spring.ai.advisor.order";
            }
        }

    }

}
