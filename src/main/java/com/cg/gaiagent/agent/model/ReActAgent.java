package com.cg.gaiagent.agent.model;

import cn.hutool.core.util.StrUtil;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.CompletableFuture;

/**
 * ReAct (Reasoning and Acting) 模式的代理抽象类
 * 实现了思考-行动的循环模式
 */
@EqualsAndHashCode(callSuper = true)
@Data
@Slf4j
public abstract class ReActAgent extends BaseAgent {

    /**
     * 处理当前状态并决定下一步行动
     *
     * @return 是否需要执行行动，true表示需要执行，false表示不需要执行
     */
    public abstract boolean think();

    /**
     * 执行决定的行动
     *
     * @return 行动执行结果
     */
    public abstract String act();

    /**
     * 执行单个步骤：思考和行动
     *
     * @return 步骤执行结果
     */
    @Override
    public String step() {
        try {
            boolean shouldAct = think();
            if (!shouldAct) {
                return "思考完成 - 无需行动";
            }
            return act();
        } catch (Exception e) {
            // 记录异常日志
            e.printStackTrace();
            return "步骤执行失败: " + e.getMessage();
        }
    }

    /**
     * 运行代理（流式输出，带事件分类）
     * <p>
     * SSE 事件约定：
     * - message: 最终回答，前端默认展示
     * - think:   思考过程，前端默认不展示（调试可开启）
     * - tool:    工具调用结果，前端默认不展示（调试可开启）
     * - status:  状态通知（开始/结束/错误）
     */
    @Override
    public SseEmitter runStream(String userPrompt) {
        SseEmitter emitter = new SseEmitter(300000L);

        CompletableFuture.runAsync(() -> {
            try {
                if (this.getState() != AgentState.IDLE) {
                    emitter.send(SseEmitter.event().name("status")
                            .data("错误：代理已在运行中"));
                    emitter.complete();
                    return;
                }
                if (StrUtil.isBlank(userPrompt)) {
                    emitter.send(SseEmitter.event().name("status")
                            .data("错误：不能使用空提示词"));
                    emitter.complete();
                    return;
                }

                // 更改状态
                this.setState(AgentState.RUNNING);
                this.getMessageList().add(
                        new org.springframework.ai.chat.messages.UserMessage(userPrompt));

                try {
                    boolean answered = false; // 是否已经输出过最终答案
                    for (int i = 0; i < this.getMaxSteps() && this.getState() != AgentState.FINISHED; i++) {
                        int stepNumber = i + 1;
                        this.setCurrentStep(stepNumber);
                        log.info("Executing step " + stepNumber + "/" + this.getMaxSteps());

                        // ① 思考阶段：文案阶段化，前端据此显示实时进度
                        emitter.send(SseEmitter.event().name("think")
                                .data(stepNumber == 1 ? "正在分析你的问题…" : "正在整理答案…"));

                        boolean shouldAct = think();

                        if (!shouldAct) {
                            // ② 最终回答 → 分段发送，模拟逐字流式（不重复调用模型）
                            String finalAnswer = getLastThinkOutput();
                            if (finalAnswer == null || finalAnswer.isEmpty()) {
                                finalAnswer = "思考完成，无需进一步操作。";
                            }
                            emitAsStream(emitter, finalAnswer);
                            answered = true;
                            this.setState(AgentState.FINISHED);
                            break;
                        }

                        // ③ 工具调用阶段
                        emitter.send(SseEmitter.event().name("tool")
                                .data("正在联网查询，请稍候…"));
                        // 工具结果已由 act() 写入消息上下文，无需把完整结果发给前端
                        act();
                    }

                    // 兜底：只要还没输出过最终答案（超步骤 或 模型调用 terminate 提前结束），都补一次输出，避免空卡片
                    if (!answered) {
                        String last = getLastThinkOutput();
                        if (last != null && !last.isBlank()) {
                            // terminate 前模型常已把最终回答写在文本里，直接发出去
                            emitAsStream(emitter, last);
                        } else {
                            emitter.send(SseEmitter.event().name("message")
                                    .data("这个任务步骤较多，我先处理到这里。你可以把问题说得更具体一些，我再帮你继续。"));
                        }
                    }
                    this.setState(AgentState.FINISHED);
                    // 正常结束信号：前端据此走 onComplete，不再误判为异常断开
                    emitter.send(SseEmitter.event().name("message").data("[DONE]"));
                    emitter.complete();
                } catch (Exception e) {
                    this.setState(AgentState.ERROR);
                    log.error("执行智能体失败", e);
                    try {
                        emitter.send(SseEmitter.event().name("status")
                                .data("执行错误: " + e.getMessage()));
                        emitter.complete();
                    } catch (Exception ex) {
                        emitter.completeWithError(ex);
                    }
                } finally {
                    this.cleanup();
                }
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        emitter.onTimeout(() -> {
            this.setState(AgentState.ERROR);
            this.cleanup();
            log.warn("SSE connection timed out");
        });

        emitter.onCompletion(() -> {
            if (this.getState() == AgentState.RUNNING) {
                this.setState(AgentState.FINISHED);
            }
            this.cleanup();
            log.info("SSE connection completed");
        });

        return emitter;
    }

    /**
     * 获取最后一次 think 的输出文本（子类实现）
     */
    protected String getLastThinkOutput() {
        return "";
    }

    /**
     * 把最终答案分段发送，模拟逐字流式效果。
     * <p>
     * 答案在 think() 阶段已一次性生成完毕，这里不重复调用模型，只是按标点/长度切块后
     * 依次以 message 事件发出，前端逐段累加即可看到“打字机”效果，体感更快。
     * 按标点切块可保证 markdown 片段相对完整，减少渲染抖动。
     */
    private void emitAsStream(SseEmitter emitter, String text) throws Exception {
        int total = text.length();
        int i = 0;
        StringBuilder buf = new StringBuilder();
        while (i < total) {
            char c = text.charAt(i);
            buf.append(c);
            i++;
            // 遇到句读或缓冲到一定长度就发一段
            boolean isBreak = c == '。' || c == '！' || c == '？' || c == '\n'
                    || c == '.' || c == ';' || c == '；' || c == ',' || c == '，';
            if (isBreak || buf.length() >= 6 || i == total) {
                emitter.send(SseEmitter.event().name("message").data(buf.toString()));
                buf.setLength(0);
                // 让前端渲染有节奏，避免整段瞬间刷出
                try {
                    Thread.sleep(18);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        // 兜底：确保剩余内容发出
        if (buf.length() > 0) {
            emitter.send(SseEmitter.event().name("message").data(buf.toString()));
        }
    }
}
