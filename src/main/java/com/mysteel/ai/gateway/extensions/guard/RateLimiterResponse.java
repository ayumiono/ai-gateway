package com.mysteel.ai.gateway.extensions.guard;

import java.io.Serializable;

import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@RequiredArgsConstructor
public class RateLimiterResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    private final boolean allowed;

    private final long tokensRemaining;
    
    private final String by;

    @Override
    public String toString() {
        return "Response{" + "allowed=" + allowed
                + ", tokensRemaining=" + tokensRemaining + ", by=" + by
                + '}';

    }

}
