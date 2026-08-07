package com.tianji.aigc.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.milvus.MilvusVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MilvusConfig {

    @Bean
    public MilvusServiceClient milvusClient() {
        return new MilvusServiceClient(
            ConnectParam.newBuilder()
                .withHost("106.52.17.40")
                .withPort(19530)
                .build()
        );
    }

    @Bean
    public VectorStore vectorStore(MilvusServiceClient client, EmbeddingModel embedding) {
        return MilvusVectorStore.builder(client, embedding)
                .collectionName("course_knowledge")
                .initializeSchema(true)  // 自动创建集合和索引，首次启动无需手动建表
                .build();
    }
}