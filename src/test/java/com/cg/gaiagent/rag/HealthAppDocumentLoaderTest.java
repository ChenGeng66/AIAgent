package com.cg.gaiagent.rag;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.stereotype.Component;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class HealthAppDocumentLoaderTest {
    @Resource
    private HealthAppDocumentLoader healthAppDocumentLoader;

    @Test
    void loadMarkdowns() {
        healthAppDocumentLoader.loadMarkdowns();
    }
}