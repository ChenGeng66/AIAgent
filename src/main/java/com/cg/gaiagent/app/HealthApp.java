package com.cg.gaiagent.app;

import com.cg.gaiagent.advisor.MyLoggerAdvisor;
import com.cg.gaiagent.chatmemory.RedisChatMemory;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.tool.ToolCallback;
// MCP 上云临时关闭，对应的 ToolCallbackProvider 字段与方法已注释
// import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY;
import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_RETRIEVE_SIZE_KEY;

@Component
@Slf4j
public class HealthApp {
    private final ChatClient chatClient;
    private final StringRedisTemplate redisTemplate;

    private static final String PERMISSION_PREFIX = "permission:user:";

    private static final String SYSTEM_PROMPT = "扮演深耕营养膳食领域的饮食规划专家。开场向用户表明身份，告知用户可咨询饮食健康相关问题。" +
            "围绕减重塑形、日常饮食优化、特殊健康需求三类场景提问：减重塑形询问目标周期、日常活动量与饮食习惯；" +
            "日常饮食优化询问就餐场景、口味偏好与饮食规律；特殊健康需求询问基础病史、饮食禁忌与身体诉求。" +
            "引导用户详述日常饮食情况、核心目标与现存困扰，以便给出专属饮食调整方案。";

    public HealthApp(ChatModel dashscopeChatModel, StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;

        //初始化基于 Redis 的对话记忆
        ChatMemory chatMemory = new RedisChatMemory(redisTemplate);

        chatClient = ChatClient.builder(dashscopeChatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(
                        // 多轮对话记忆
                        new MessageChatMemoryAdvisor(chatMemory),
                        //自定义日志拦截器，可按需开启
                        new MyLoggerAdvisor()
                        //自定义推理增强Advisor，可按需开启
                        //new ReReadingAdvisor()
                )
                .build();
    }

    /**
     * AI基础对话（支持多轮对话记忆）
     */
    public String doChat(String message, String chatId, String userId) {
        // 前置权限校验
        if (!checkPermission(userId)) {
            return "抱歉，您暂无权限使用此功能，请联系管理员开通权限。";
        }

        ChatResponse chatResponse = chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("content:{}", content);
        return content;
    }

    /**
     * AI基础对话（支持多轮对话记忆）-流式输出
     */
    public Flux<String> doChatByStream(String message, String chatId, String userId) {
        // 前置权限校验
        if (!checkPermission(userId)) {
            return Flux.just("抱歉，您暂无权限使用此功能，请联系管理员开通权限。");
        }

        return chatClient
                .prompt()
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .stream()
                .content();
    }


    //定义一个报告类用于存放AI输出的内容
    record HealthReport(String title, List<String> suggestions) {
    }

    /**
     * AI健康报告功能（实战结构化输出）
     */
    public HealthReport doChatWithReport(String message, String chatId, String userId) {
        // 前置权限校验
        if (!checkPermission(userId)) {
            throw new RuntimeException("用户 " + userId + " 暂无权限访问此功能");
        }

        HealthReport healthReport = chatClient
                .prompt()
                .system(SYSTEM_PROMPT + "每次对话完都要生成健康结果，标题为{用户名}的健康报告，内容为建议列表")
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .call()
                .entity(HealthReport.class);
        log.info("healthReport:{}", healthReport);
        return healthReport;
    }

    /**
     * Redis 权限校验
     * @return true=有权限, false=无权限
     */
    private boolean checkPermission(String userId) {
        if (userId == null || userId.isEmpty()) {
            log.warn("权限校验失败: 未提供 userId");
            return false;
        }
        try {
            String key = PERMISSION_PREFIX + userId;
            Map<Object, Object> perm = redisTemplate.opsForHash().entries(key);
            if (perm.isEmpty()) {
                log.warn("权限校验失败: userId={} 不存在", userId);
                return false;
            }
            String status = String.valueOf(perm.getOrDefault("status", ""));
            if ("banned".equals(status)) {
                log.warn("权限校验失败: userId={} 已被封禁", userId);
                return false;
            }
            String quotaStr = String.valueOf(perm.getOrDefault("quota", "0"));
            int quota = Integer.parseInt(quotaStr);
            if (quota != -1 && quota <= 0) {
                log.warn("权限校验失败: userId={} 配额已用完", userId);
                return false;
            }
            log.info("权限校验通过: userId={}, quota={}", userId, quota);
            return true;
        } catch (Exception e) {
            log.error("Redis 异常，降级放行: {}", e.getMessage());
            return true; // Redis 不可用时不阻塞业务
        }
    }


    //AI健康知识库问答功能

    @Resource
    private VectorStore loveAppVectorStore;


    /**
     * 和RAG 知识库进行对话
     * @param message
     * @param chatId
     * @return
     */
    public String doChatWithRag(String message, String chatId, String userId) {
        // 前置权限校验
        if (!checkPermission(userId)) {
            return "抱歉，您暂无权限使用此功能，请联系管理员开通权限。";
        }

        ChatResponse chatResponse = chatClient
                .prompt()
                .system(SYSTEM_PROMPT + "回答规则：优先根据知识库内容直接给出具体可操作的建议，不要反复追问用户情况。除非知识库完全无法覆盖用户的问题或信息确实不足以给出建议，否则直接回答。")
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                // 应用知识库问答
                .advisors(new QuestionAnswerAdvisor(loveAppVectorStore))
                .call()
                .chatResponse();
        String content = chatResponse.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    //AI 调用工具能力
    @Resource
    private ToolCallback[] allTools;

    /**
     * AI 健康报告功能（支持调用工具）
     * @param message
     * @param chatId
     * @return
     */

    public String doChatWithTools(String message, String chatId) {
        ChatResponse response = chatClient
                .prompt()
                .system("你是AI助手，拥有多种工具能力。优先直接使用工具完成任务，不要反问用户，不要追问。调用工具时只调用最相关的一个工具即可。")
                .user(message)
                .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
                        .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
                .tools(allTools)
                .call()
                .chatResponse();
        String content = response.getResult().getOutput().getText();
        log.info("content: {}", content);
        return content;
    }

    // ==================== MCP 相关：上云临时关闭 ====================
    // 生产环境不部署 cg-image-search-mcp-server 的 jar，也不走 stdio 拉起子进程，
    // 因此 spring.ai.mcp.client 已在 application-prod.yml 中注释掉。
    // 依赖注入的字段必须一并注释，否则 MCP 关闭后容器里没有 ToolCallbackProvider Bean，
    // @Resource 会在启动时抛 NoSuchBeanDefinitionException。
    // 恢复时连同 application-prod.yml 中的 mcp 配置一起取消注释即可。
    //
    // //AI调用mcp服务
    // @Resource
    // private ToolCallbackProvider toolCallbackProvider;
    //
    // /**
    //  * AI健康报告功能（调用MCP服务）
    //  * @param message
    //  * @param chatId
    //  * @return
    //  */
    // public String doChatWithMcp(String message, String chatId) {
    //     ChatResponse response = chatClient
    //             .prompt()
    //             .system("你是AI助手，拥有多种MCP服务工具。优先直接使用工具完成任务，不要反问用户，不要追问。")
    //             .user(message)
    //             .advisors(spec -> spec.param(CHAT_MEMORY_CONVERSATION_ID_KEY, chatId)
    //                     .param(CHAT_MEMORY_RETRIEVE_SIZE_KEY, 10))
    //             .tools(toolCallbackProvider)
    //             .call()
    //             .chatResponse();
    //     String content = response.getResult().getOutput().getText();
    //     log.info("content: {}", content);
    //     return content;
    // }



}
