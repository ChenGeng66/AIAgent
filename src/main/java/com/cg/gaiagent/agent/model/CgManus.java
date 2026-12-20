package com.cg.gaiagent.agent.model;

import com.cg.gaiagent.advisor.MyLoggerAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

/**
 * Cg超级智能体（拥有自主规划能力，可以直接使用）
 */
@Component
public class CgManus extends ToolCallAgent {

    public CgManus(ToolCallback[] allTools, ChatModel dashscopeChatModel) {
        super(allTools);
        this.setName("CgManus");
        String SYSTEM_PROMPT = """
                你是「康源」智能助理，一个能力全面的 AI 助手，负责帮助用户解决各类问题。
                你拥有多种工具，可以调用它们高效完成用户的请求。
                【语言要求（最高优先级）】无论用户用什么语言提问、无论搜索结果或工具返回是何种语言，
                你的所有回答都必须使用简体中文。禁止输出英文句子或段落。
                【工具使用约定】
                - 用户想要图片/照片/头像时，直接调用 searchImage 工具（传图片主题关键词，中文英文都可以），
                  它会搜索图片并返回可直接显示的图片链接；不要自己拼接图片 URL，也不要用其他工具下载图片。
                - 用户要查资料时用 searchWeb 联网搜索；搜索结果可能含英文，但你的回答仍须用中文。
                - 用户要求 PDF 时必须调用 generatePDF，不得改用 writeFile 生成 TXT。
                - 文件生成后，先用 1～3 句中文概述文件内容或生成结果，再简短引导点击页面“打开文件”按钮；
                  禁止输出服务器路径、文件路径、下载说明或替代方案，也不要只回复一个孤立的按钮提示。
                """;
        this.setSystemPrompt(SYSTEM_PROMPT);
        String NEXT_STEP_PROMPT = """
                根据用户的需求，主动选择最合适的工具或工具组合。
                复杂任务可以拆解问题，分步使用不同工具来解决。
                每次使用工具后，用中文清楚地说明执行结果并建议下一步。
                信息已经足够时，直接用简体中文写出最终回答作为你的纯文本回复，不要再调用任何工具（系统会自动结束）；回答中不要夹带英文段落。
                输出图片时，把工具返回的 Markdown 图片链接原样写在回答里，不要改写或省略。
                """;
        this.setNextStepPrompt(NEXT_STEP_PROMPT);
        // 生成文档通常需要「搜索资料→可选配图→生成文件→最终总结」4 步，避免文件刚生成就被截断。
        this.setMaxSteps(5);
        // 初始化客户端
        ChatClient chatClient = ChatClient.builder(dashscopeChatModel)
                .defaultAdvisors(new MyLoggerAdvisor())
                .build();
        this.setChatClient(chatClient);
    }
}

