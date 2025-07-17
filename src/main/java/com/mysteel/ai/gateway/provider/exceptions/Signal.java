package com.mysteel.ai.gateway.provider.exceptions;

/**
 * 标识性接口，如果错误类实现了此接口，表示它允许在advisorChain中传播，advisor对此类错误会进行业务处理
 */
public interface Signal {

}
