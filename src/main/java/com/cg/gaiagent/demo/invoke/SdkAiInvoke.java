package com.cg.gaiagent.demo.invoke;

import com.alibaba.dashscope.aigc.generation.Generation;
import com.alibaba.dashscope.aigc.generation.GenerationParam;
import com.alibaba.dashscope.aigc.generation.GenerationResult;
import com.alibaba.dashscope.common.Message;
import com.alibaba.dashscope.common.Role;
import com.alibaba.dashscope.exception.ApiException;
import com.alibaba.dashscope.exception.InputRequiredException;
import com.alibaba.dashscope.exception.NoApiKeyException;
import com.alibaba.dashscope.utils.Constants;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * DashScope SDK 大模型调用
 */
@Component
public class SdkAiInvoke {

    private static final String DEFAULT_SYSTEM = "you are a helpful assistant";

    @PostConstruct
    public void init() {
        Constants.apiKey = TestApiKey.API_KEY;
    }

    /**
     * 非流式调用（使用默认 System Message）
     */
    public String call(String userMsg) throws ApiException, NoApiKeyException, InputRequiredException {
        return call(DEFAULT_SYSTEM, userMsg);
    }

    /**
     * 流式调用（使用默认 System Message）
     */
    public void callStream(String userMsg) throws ApiException, NoApiKeyException, InputRequiredException {
        callStream(DEFAULT_SYSTEM, userMsg);
    }

    /**
     * 非流式调用
     */
    public String call(String systemMsg, String userMsg) throws ApiException, NoApiKeyException, InputRequiredException {
        Generation gen = new Generation();

        Message systemMsgObj = Message.builder()
                .role(Role.SYSTEM.getValue())
                .content(systemMsg)
                .build();

        Message userMsgObj = Message.builder()
                .role(Role.USER.getValue())
                .content(userMsg)
                .build();

        List<Message> messages = Arrays.asList(systemMsgObj, userMsgObj);

        GenerationParam param = GenerationParam.builder()
                .model("qwen-plus")
                .messages(messages)
                .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                .build();

        GenerationResult result = gen.call(param);
        return result.getOutput().getChoices().get(0).getMessage().getContent();
    }

    /**
     * 流式调用
     */
    public void callStream(String systemMsg, String userMsg) throws ApiException, NoApiKeyException, InputRequiredException {
        Generation gen = new Generation();

        Message systemMsgObj = Message.builder()
                .role(Role.SYSTEM.getValue())
                .content(systemMsg)
                .build();

        Message userMsgObj = Message.builder()
                .role(Role.USER.getValue())
                .content(userMsg)
                .build();

        List<Message> messages = Arrays.asList(systemMsgObj, userMsgObj);

        GenerationParam param = GenerationParam.builder()
                .model("qwen-plus")
                .messages(messages)
                .resultFormat(GenerationParam.ResultFormat.MESSAGE)
                .incrementalOutput(true)
                .build();

        gen.streamCall(param).forEach(frame -> {
            String content = frame.getOutput().getChoices().get(0).getMessage().getContent();
            System.out.print(content);
        });
    }

    public static void main(String[] args) {
        // 设置 API Key
        Constants.apiKey = TestApiKey.API_KEY;

        SdkAiInvoke invoke = new SdkAiInvoke();

        // 测试非流式调用
        System.out.println("=== 非流式调用 ===");
        try {
            String result = invoke.call("用一句话介绍Java语言");
            System.out.println(result);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 测试流式调用
        System.out.println("\n=== 流式调用 ===");
        try {
            invoke.callStream("用一句话介绍Spring Boot");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
