package com.cg.gaiagent.app;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class LoveAppTest {

    @Resource
    private LoveApp loveApp;

    @Test
    void testChat() {
        String chatId = UUID.randomUUID().toString();
        //第一轮
        String message =  "你好，我是帅哥";
        String answer = loveApp.doChat(message,chatId);
        //第二轮
        message = "早上怎么吃才比较健康";
        answer = loveApp.doChat(message,chatId);
        Assertions.assertNotNull(answer);
        //第三轮
        message = "我叫什么来着，刚才和你说过了";
        answer = loveApp.doChat(message,chatId);
        Assertions.assertNotNull(answer);
    }
}