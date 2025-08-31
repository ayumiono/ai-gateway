package com.mysteel.ai.gateway.schedule;

import com.mysteel.ai.gateway.DTO.AiRouteComsumerCredentialDTO;
import com.mysteel.ai.gateway.DTO.AiRouteDTO;
import com.mysteel.ai.gateway.DTO.AiRouteModelRuleDTO;
import com.mysteel.ai.gateway.DTO.AiRouteRuleDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
@EnableScheduling
public class RouteScheduleJob {
    public static Map<String, AiRouteInfo> routeDTOMap = new HashMap<>();
    public static Map<Long, List<AiRouteModelRuleDTO>> routeModelRuleDTOMap = new HashMap<>();
    public static Map<Long, List<AiRouteComsumerCredentialDTO>> routeComsumerCredentialDTOMap = new HashMap<>();

    static {
        AiRouteInfo aiRouteInfo = new AiRouteInfo();
        aiRouteInfo.setRoutePath("/");
        aiRouteInfo.setId(1L);
        aiRouteInfo.setModelInfos(new TreeMap<>());

        routeDTOMap.put("deepseek-r1", aiRouteInfo);

        AiModelInfo aliModelInfo = new AiModelInfo();

        aliModelInfo.setModelName("deepseek-r1");
        aliModelInfo.setUrl("dashscope.aliyuncs.com");
        aliModelInfo.setKeys(new HashSet<>());
        aliModelInfo.getKeys().add("sk-b03db1aae57d4c51894d9eaf50772306");

        aiRouteInfo.getModelInfos().put(60d, aliModelInfo);

        AiModelInfo fosunModelInfo = new AiModelInfo();

        fosunModelInfo.setModelName("deepseek-r1");
        fosunModelInfo.setUrl("aiop.fosun.com");
        fosunModelInfo.setKeys(new HashSet<>());
        fosunModelInfo.getKeys().add("eyJ0eXAiOiJKV1QiLCJh.eyJhcHBfa2V5IjoiNWQx.RgxPIPwWmnM7RXtAVcX2.vip2025");

        aiRouteInfo.getModelInfos().put(40d, fosunModelInfo);

        aiRouteInfo.setAllowedKeys(new HashSet<>());
        aiRouteInfo.getAllowedKeys().add("eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJuYW1lIjoibXlzdGVlbC1jaGF0LXJhZy1zZXJ2aWNlIiwicmVzdHJpY3Rpb24iOnsibW9kZWxzIjpbImRlZXBzZWVrLXIxIiwiZGVlcHNlZWstdjMiLCJxd2VuLXBsdXMiLCJxd2VuLXR1cmJvIiwiYmdlX20zIl0sInF1b3RhIjpudWxsLCJjb25jdXJyZW50IjoxMDB9LCJhdXRob3JpdGllcyI6bnVsbH0.fKEBAMLATLOPyMww--M8p19QmoF6pisElu6GylFj9Jg");
    }
}
