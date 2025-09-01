package com.mysteel.ai.gateway.schedule;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
public class AiRouteInfo {
    /**
     * 编号
     */
    private Long id;

    /**
     * 名称
     */
    private String routeName;

    /**
     * 类型
     */
    private String routePath;

    /**
     * 是否删除 1-删除；0-未删除
     */
    private Integer isDeleted;

    /**
     * 创建者id
     */
    private Long creatorId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 修改人id
     */
    private Long modifierId;

    /**
     * 修改时间
     */
    private LocalDateTime updateTime;

    /**
     * 目标模型列表
     */
//    private TreeMap<Double, AiModelInfo> modelInfos;
    private List<AiRouteModelRule> modelInfos;
    /**
     * 允许的鉴权
     */
    private Set<String> allowedKeys;
}
