package com.tianji.aigc.agent;

import com.tianji.aigc.config.RecommendAgentConfig;
import com.tianji.aigc.enums.AgentTypeEnum;
import com.tianji.common.utils.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class RecommendAgent extends AbstractAgent {

    private final RecommendAgentConfig recommendAgentConfig;
    private final VectorStore vectorStore;

    @Override
    public String systemMessage() {
        return this.recommendAgentConfig.getText().get();
    }

    @Override
    public AgentTypeEnum getAgentType() {
        return AgentTypeEnum.RECOMMEND;
    }

    @Override
    public List<Advisor> advisors() {
        // 创建RAG增强：从Milvus检索相关文档后注入LLM上下文
        var documentRetriever = VectorStoreDocumentRetriever.builder()
                .vectorStore(this.vectorStore)
                .similarityThreshold(0.6d)
                .topK(6)
                .build();
        var ragAdvisor = RetrievalAugmentationAdvisor.builder()
                .documentRetriever(documentRetriever)
                .build();
        return List.of(ragAdvisor);
    }

    // tools() 不重写，使用 SpringAIConfig 中 defaultTools 全局注册的 CourseTools

    @Override
    public Map<String, Object> toolContext(String sessionId, String requestId) {
        var userId = UserContext.getUser();
        return Map.of(
                "userId", userId, // 设置用户id参数
                "requestId", requestId  // 设置请求id参数
        );
    }

}
