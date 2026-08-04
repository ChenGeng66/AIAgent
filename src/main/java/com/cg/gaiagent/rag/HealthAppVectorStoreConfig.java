package com.cg.gaiagent.rag;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import jakarta.annotation.Resource;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.yaml.snakeyaml.scanner.ScannerImpl;

import java.util.List;

/**
 * 健康守卫向量数据库配置（初始化基于内存的向量数据库Bean）
 */
@Configuration
public class HealthAppVectorStoreConfig {

    @Resource
    private HealthAppDocumentLoader healthAppDocumentLoader;

    @Resource
    private MyKeywordEnrich myKeywordEnrich;

    @Bean
    VectorStore healthAppVectorStore(EmbeddingModel dashsopeEmbeddingModel) {
        // 初始化向量数据库
        SimpleVectorStore simpleVectorStore = SimpleVectorStore.builder(dashsopeEmbeddingModel).build();
        // 加载文档
        List<Document> documentList = healthAppDocumentLoader.loadMarkdowns();
        //自动补充关键词元信息
        List<Document> enrichDocuments = myKeywordEnrich.enrichDocuments(documentList);

        // 添加数据
        simpleVectorStore.add(enrichDocuments);
        return simpleVectorStore;
    }
}
