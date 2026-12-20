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
        String message = "你好，我是帅哥";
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
        String message = "你好，我是帅哥,我现在169斤，想减脂，但是我不知道三餐要怎么吃";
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

    // ==================== 工具测试（每个工具独立测试，避免上下文过大导致超时） ====================

    @Test
    void testSearchTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "帮我搜索一下Java 21有什么新特性";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 搜索工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testScrapingTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "抓取网页 https://www.baidu.com 的内容，提取标题";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 网页抓取结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testDownloadTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "下载图片 https://www.baidu.com/img/PCtm_d9c8750bed0b3c7d089fa7d55720d6cf.png 并保存为 baidu_logo.png";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 下载工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testTerminalTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "执行终端命令 dir，列出当前目录文件";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 终端工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testFileTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "读取文件 pom.xml 的内容";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 文件工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testPDFTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "生成一份'一周减脂计划'PDF，包含早餐午餐晚餐和运动安排";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== PDF工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }

    @Test
    void testTimeTool() {
        String chatId = UUID.randomUUID().toString();
        String message = "现在几点了";
        String answer = healthApp.doChatWithTools(message, chatId);
        System.out.println("=== 时间工具结果 ===");
        System.out.println(answer);
        Assertions.assertNotNull(answer);
    }


    // MCP 上云临时关闭，doChatWithMcp 已注释，此处同步注释避免编译失败。
    // 注意 -DskipTests 只跳过执行、不跳过测试代码编译，所以这里不能留。
    // @Test
    // void doChatWithMcp() {
    //     String chatId = UUID.randomUUID().toString();
    //     // 测试地图 MCP
    //     String message = "我的另一半居住在上海静安区，请帮我找到 5 公里内合适的约会地点";
    //     String answer = healthApp.doChatWithMcp(message, chatId);
    //
    //     // 测试图片搜索 MCP
    //     // String message = "帮我搜索一些健康食物的图片";
    //     // String answer = healthApp.doChatWithMcp(message, chatId);
    //     Assertions.assertNotNull(answer);
    // }

}
