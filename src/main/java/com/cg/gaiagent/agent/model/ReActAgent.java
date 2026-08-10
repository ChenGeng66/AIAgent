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
                    for (int i = 0; i < this.getMaxSteps() && this.getState() != AgentState.FINISHED; i++) {
                        int stepNumber = i + 1;
                        this.setCurrentStep(stepNumber);
                        log.info("Executing step " + stepNumber + "/" + this.getMaxSteps());

                        // ① 思考阶段
                        emitter.send(SseEmitter.event().name("think")
                                .data("第 " + stepNumber + " 步思考中..."));

                        boolean shouldAct = think();

                        if (!shouldAct) {
                            // ② 最终回答 → message 事件
                            String finalAnswer = getLastThinkOutput();
                            if (finalAnswer != null && !finalAnswer.isEmpty()) {
                                emitter.send(SseEmitter.event().name("message")
                                        .data(finalAnswer));
                            } else {
                                emitter.send(SseEmitter.event().name("message")
                                        .data("思考完成，无需进一步操作。"));
                            }
                            this.setState(AgentState.FINISHED);
                            break;
                        }

                        // ③ 工具调用阶段
                        String actResult = act();
                        emitter.send(SseEmitter.event().name("tool")
                                .data(actResult));
                    }

                    // 检查是否超出步骤限制
                    if (this.getCurrentStep() >= this.getMaxSteps()) {
                        this.setState(AgentState.FINISHED);
                        emitter.send(SseEmitter.event().name("status")
                                .data("执行结束：已达到最大步骤限制"));
                    }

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
}
