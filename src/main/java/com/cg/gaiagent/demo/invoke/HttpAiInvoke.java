package com.cg.gaiagent.demo.invoke;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * DashScope HTTP 方式大模型调用
 * 纯 HTTP 请求，不依赖官方 SDK
 */
public class HttpAiInvoke {

    private static final String API_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";
    private static final String MODEL = "qwen-plus";
    private static final String DEFAULT_SYSTEM = "you are a helpful assistant";

    /**
     * 非流式调用
     */
    public String call(String systemMsg, String userMsg) {
        String body = buildBody(systemMsg, userMsg, false);

        HttpResponse response = HttpRequest.post(API_URL)
                .header("Authorization", "Bearer " + TestApiKey.API_KEY)
                .header("Content-Type", "application/json")
                .body(body)
                .execute();

        JSONObject json = JSONUtil.parseObj(response.body());
        return json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getStr("content");
    }

    /**
     * 非流式调用（默认 System Message）
     */
    public String call(String userMsg) {
        return call(DEFAULT_SYSTEM, userMsg);
    }

    /**
     * 流式调用
     */
    public void callStream(String systemMsg, String userMsg) {
        String body = buildBody(systemMsg, userMsg, true);

        HttpResponse response = HttpRequest.post(API_URL)
                .header("Authorization", "Bearer " + TestApiKey.API_KEY)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .body(body)
                .execute();

        new BufferedReader(new InputStreamReader(response.bodyStream(), StandardCharsets.UTF_8))
                .lines()
                .filter(line -> line.startsWith("data: "))
                .map(line -> StrUtil.removePrefix(line, "data: "))
                .filter(data -> !"[DONE]".equals(data))
                .forEach(data -> {
                    JSONObject json = JSONUtil.parseObj(data);
                    String content = json.getJSONArray("choices")
                            .getJSONObject(0)
                            .getJSONObject("delta")
                            .getStr("content");
                    if (content != null) {
                        System.out.print(content);
                    }
                });
    }

    /**
     * 流式调用（默认 System Message）
     */
    public void callStream(String userMsg) {
        callStream(DEFAULT_SYSTEM, userMsg);
    }

    /**
     * 构建请求体 JSON
     */
    private String buildBody(String systemMsg, String userMsg, boolean stream) {
        JSONArray messages = JSONUtil.createArray();
        messages.add(JSONUtil.createObj()
                .set("role", "system")
                .set("content", systemMsg));
        messages.add(JSONUtil.createObj()
                .set("role", "user")
                .set("content", userMsg));

        return JSONUtil.createObj()
                .set("model", MODEL)
                .set("messages", messages)
                .set("stream", stream)
                .toString();
    }

    public static void main(String[] args) {
        HttpAiInvoke invoke = new HttpAiInvoke();

        // 测试非流式
        System.out.println("=== HTTP 非流式调用 ===");
        String result = invoke.call("用一句话介绍Java语言");
        System.out.println(result);

        // 测试流式
        System.out.println("\n=== HTTP 流式调用 ===");
        invoke.callStream("用一句话介绍Spring Boot");
    }
}
