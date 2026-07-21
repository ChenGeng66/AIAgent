package com.cg.gaiagent.app;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

@SpringBootTest
class HealthAppTest {

    @Resource
    private HealthApp healthApp;

    @Test
    void testChat() {
        String chatId = UUID.randomUUID().toString();
        //第一轮
        String message =  "你好，我是帅哥";
        String answer = healthApp.doChat(message, chatId, "test01");
        //第二轮
        message = "早上怎么吃才比较健康";
        answer = healthApp.doChat(message, chatId, "test01");
        Assertions.assertNotNull(answer);
        //第三轮
        message = "我叫什么来着，刚才和你说过了";
        answer = healthApp.doChat(message, chatId, "test01");
        Assertions.assertNotNull(answer);
    }

    @Test
    void doChatWithReport() {
        String chatId = UUID.randomUUID().toString();
        String message =  "你好，我是帅哥,我现在169斤，想减脂，但是我不知道三餐要怎么吃";
        HealthApp.HealthReport healthReport = healthApp.doChatWithReport(message, chatId, "test01");
        Assertions.assertNotNull(healthReport);
    }

    @Test
    void doChatWithRag() {
        String chatId = UUID.randomUUID().toString();
        String message = "减脂期间早餐应该怎么吃？";
        String answer = healthApp.doChatWithRag(message, chatId, "test01");
        Assertions.assertNotNull(answer);
    }
}