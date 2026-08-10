package com.cg.gaiagent.agent.model;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CgManusTest {

    @Resource
    private CgManus cgManus;

    @Test
    void run() {
        String userPrompt = """  
                我的居住在上海静安区，请帮我找到 5 公里内合适的运动地点，  
                并结合一些网络图片，制定一份详细的饮食计划，  
                并以 PDF 格式输出""";
        String answer = cgManus.run(userPrompt);
        Assertions.assertNotNull(answer);
    }
}
