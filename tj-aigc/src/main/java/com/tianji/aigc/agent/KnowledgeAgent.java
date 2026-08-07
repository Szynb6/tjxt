package com.tianji.aigc.agent;

import com.tianji.aigc.config.KnowledgeAgentConfig;
import com.tianji.aigc.enums.AgentTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KnowledgeAgent extends AbstractAgent {

    private final KnowledgeAgentConfig knowledgeAgentConfig;

    @Override
    public String systemMessage() {
        return this.knowledgeAgentConfig.getText().get();
    }

    @Override
    public AgentTypeEnum getAgentType() {
        return AgentTypeEnum.KNOWLEDGE;
    }

}
