package com.cg.gaiagent.controller;

import com.cg.gaiagent.agent.model.CgManus;
import com.cg.gaiagent.app.HealthApp;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;

@RestController
@RequestMapping("/ai")
public class AiController {

    @Resource
    private HealthApp healthApp;

    @GetMapping("/love_app/chat/sync")
    public String doChatWithHealthAppSync(String message, String chatId, String userId) {
        return healthApp.doChat(message, chatId, userId);
    }

    @GetMapping("/love_app/chat/sse/emitter")
    public SseEmitter doChatWithHealthAppSseEmitter(String message, String chatId,String userId) {
        // 创建一个超时时间较长的 SseEmitter
        SseEmitter emitter = new SseEmitter(180000L); // 3分钟超时
        // 获取 Flux 数据流并直接订阅
        healthApp.doChatByStream(message, chatId,userId)
                .subscribe(
                        // 处理每条消息
                        chunk -> {
                            try {
                                emitter.send(chunk);
                            } catch (IOException e) {
                                emitter.completeWithError(e);
                            }
                        },
                        // 处理错误
                        emitter::completeWithError,
                        // 处理完成
                        emitter::complete
                );
        // 返回emitter
        return emitter;
    }

    @Resource
    private ToolCallback[] allTools;

    @Resource
    private ChatModel dashscopeChatModel;

    /**
     * 流式调用 Manus 超级智能体
     *
     * @param message
     * @return
     */
    @GetMapping("/manus/chat")
    public SseEmitter doChatWithManus(String message) {
        CgManus yuManus = new CgManus(allTools, dashscopeChatModel);
        return yuManus.runStream(message);
    }


}

