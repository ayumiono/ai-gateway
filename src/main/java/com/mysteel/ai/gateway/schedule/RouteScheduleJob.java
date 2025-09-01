package com.mysteel.ai.gateway.schedule;

import com.mysteel.ai.gateway.DTO.*;
import com.mysteel.ai.gateway.service.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.*;

@Slf4j
@Component
@EnableScheduling
public class RouteScheduleJob {
    public static Map<String, AiRouteInfo> routeDTOMap = new HashMap<>();
    public static Map<Long, List<AiRouteModelRuleDTO>> routeModelRuleDTOMap = new HashMap<>();
    public static Map<Long, List<AiRouteComsumerCredentialDTO>> routeComsumerCredentialDTOMap = new HashMap<>();

    private AiRouteService aiRouteService;
    private AiRouteRuleService aiRouteRuleService;
    private AiRouteModelRuleService aiRouteModelRuleService;
    private AiModelService aiModelService;
    private AiModelProviderService aiModelProviderService;
    private AiModelProviderKeyService aiModelProviderKeyService;

    static {
        //deepseek官方模型
                AiRouteInfo aiRouteInfo = new AiRouteInfo();
        aiRouteInfo.setRoutePath("/");
        aiRouteInfo.setId(1L);
        aiRouteInfo.setModelInfos(new ArrayList<>());

        routeDTOMap.put("deepseek-chat", aiRouteInfo);

        AiRouteModelRule chat = new AiRouteModelRule();

        chat.setModelName("deepseek-chat");
        chat.setUrl("https://api.deepseek.com/chat/completions");
        chat.setKeys(new ArrayList<>());
        chat.getKeys().add("sk-1589d9f039f14b27960cef81343df406");
        chat.getKeys().add("sk-9ca35b813d594b2f891db33b54e659d5");

        aiRouteInfo.getModelInfos().add(chat);

        AiRouteModelRule reasoner = new AiRouteModelRule();

        reasoner.setModelName("deepseek-reasoner");
        reasoner.setUrl("https://api.deepseek.com/chat/completions");
        reasoner.setKeys(new ArrayList<>());
        reasoner.getKeys().add("sk-1589d9f039f14b27960cef81343df406");
        reasoner.getKeys().add("sk-9ca35b813d594b2f891db33b54e659d5");

        aiRouteInfo.getModelInfos().add(reasoner);

        aiRouteInfo.setAllowedKeys(new HashSet<>());
        aiRouteInfo.getAllowedKeys().add("eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJuYW1lIjoibXlzdGVlbC1jaGF0LXJhZy1zZXJ2aWNlIiwicmVzdHJpY3Rpb24iOnsibW9kZWxzIjpbImRlZXBzZWVrLXIxIiwiZGVlcHNlZWstdjMiLCJxd2VuLXBsdXMiLCJxd2VuLXR1cmJvIiwiYmdlX20zIl0sInF1b3RhIjpudWxsLCJjb25jdXJyZW50IjoxMDB9LCJhdXRob3JpdGllcyI6bnVsbH0.fKEBAMLATLOPyMww--M8p19QmoF6pisElu6GylFj9Jg");
    }

//    @Scheduled(fixedRate = 120000)
    private void loadRouteInfo() {
        //查询所有路由
        AiRouteQuery aiRouteQuery = new AiRouteQuery();
        aiRouteQuery.setPageSize(100000L);
        List<AiRouteDTO> aiRouteDTOS = aiRouteService.queryPage(aiRouteQuery).getRecords();

        for (AiRouteDTO aiRouteDTO : aiRouteDTOS) {
            //构建AiRouteInfo
            AiRouteInfo aiRouteInfo = new AiRouteInfo();

            aiRouteInfo.setId(aiRouteDTO.getId());
            aiRouteInfo.setRouteName(aiRouteDTO.getRouteName());
            aiRouteInfo.setRoutePath(aiRouteDTO.getRoutePath());

            List<AiRouteRuleDTO> aiRouteRuleDTOS = aiRouteRuleService.queryListByRouteId(aiRouteDTO.getId());

            //目前匹配规则只有一条
            if (CollectionUtils.isEmpty(aiRouteRuleDTOS)) {
                log.error("id:{}, name:{}路由未配置匹配规则", aiRouteDTO.getId(), aiRouteDTO.getRouteName());

                continue;
            }

            List<AiRouteModelRuleDTO> aiRouteModelRuleDTOS = aiRouteModelRuleService.queryListByRouteId(aiRouteDTO.getId());

            if (CollectionUtils.isEmpty(aiRouteModelRuleDTOS)) {
                log.error("id:{}, name:{}路由未配置目标模型", aiRouteDTO.getId(), aiRouteDTO.getRouteName());

                continue;
            }

            aiRouteInfo.setModelInfos(new ArrayList<>());

            //构建AiModelInfo
            for (AiRouteModelRuleDTO aiRouteModelRuleDTO : aiRouteModelRuleDTOS) {
                AiModelDTO aiModelDTO = aiModelService.getById(aiRouteModelRuleDTO.getTargetModelId());
                AiModelProviderDTO aiModelProviderDTO = aiModelProviderService.getById(aiModelDTO.getProviderId());

                if (aiModelDTO == null || aiModelProviderDTO == null) {
                    log.error("routeId:{}, modelRuleId:{}路由模型或者供应商不存在", aiRouteModelRuleDTO.getRouteId(), aiRouteModelRuleDTO.getId());

                    continue;
                }

                AiRouteModelRule aiModelInfo = new AiRouteModelRule();
                aiModelInfo.setId(aiRouteModelRuleDTO.getId());
                aiModelInfo.setModelName(aiModelDTO.getModelName());

                aiModelInfo.setUrl(StringUtils.isEmpty(aiModelDTO.getModelUrl()) ? aiModelProviderDTO.getBaseUrl() : aiModelDTO.getModelUrl());

                if (StringUtils.isEmpty(aiModelInfo.getUrl())) {
                    log.error("routeId:{}, modelRuleId:{}路由模型或者供应商的url不存在", aiRouteModelRuleDTO.getRouteId(), aiRouteModelRuleDTO.getId());

                    continue;
                }

                List<AiModelProviderKeyDTO> aiModelProviderKeyDTOS = aiModelProviderKeyService.queryListByProviderId(aiRouteModelRuleDTO.getTargetProviderId());

                if (!CollectionUtils.isEmpty(aiModelProviderKeyDTOS)) {
                    aiModelInfo.setKeys(new ArrayList<>());

                    for (AiModelProviderKeyDTO aiModelProviderKeyDTO : aiModelProviderKeyDTOS) {
                        if (StringUtils.isNotBlank(aiModelProviderKeyDTO.getApiKey())) {
                            aiModelInfo.getKeys().add(aiModelProviderKeyDTO.getApiKey());
                        }
                    }
                }

                aiRouteInfo.getModelInfos().add(aiModelInfo);
            }

            AiRouteRuleDTO aiRouteRuleDTO = aiRouteRuleDTOS.get(0);

            routeDTOMap.put(aiRouteRuleDTO.getMatchValue(), aiRouteInfo);
        }
    }
}
