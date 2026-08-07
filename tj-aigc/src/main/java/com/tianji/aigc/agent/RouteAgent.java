package com.tianji.aigc.agent;

import com.tianji.aigc.config.RouteAgentConfig;
import com.tianji.aigc.enums.AgentTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 路由智能体
 */
@Component
@RequiredArgsConstructor
public class RouteAgent extends AbstractAgent {

    private final RouteAgentConfig routeAgentConfig;

    @Override
    public String systemMessage() {
        return this.routeAgentConfig.getText().get();
    }

    @Override
    public AgentTypeEnum getAgentType() {
        return AgentTypeEnum.ROUTE;
    }

}
