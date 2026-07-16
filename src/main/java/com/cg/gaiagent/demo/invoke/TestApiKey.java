package com.cg.gaiagent.demo.invoke;

/**
 * DashScope API Key 常量接口
 * 从系统环境变量 DASHSCOPE_API_KEY 中读取密钥
 */
public interface TestApiKey {

    String API_KEY = System.getenv("DASHSCOPE_API_KEY");
}
