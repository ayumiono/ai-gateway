package com.mysteel.ai.gateway.schedule;

import lombok.Data;

import java.util.List;

@Data
public class AiRouteModelRule {

    /**
     * 编号
     */
    private Long id;

    /**
     * 名称
     */
    private String modelName;

    /**
     * 类型
     */
    private Integer modelType;

    /**
     * 类型名称
     */
    private String modelTypeName;

    /**
     * 模型供应商id
     */
    private Long providerId;

    /**
     * 模型供应商名称
     */
    private String providerName;

    /**
     * key
     */
    private List<String> keys;

    /**
     * 模型访问地址
     */
    private String url;

    /**
     * 每分钟请求数限制
     */
    private Integer rpmLimit;

    /**
     * 每分钟token数限制
     */
    private Integer tpmLimit;
}
