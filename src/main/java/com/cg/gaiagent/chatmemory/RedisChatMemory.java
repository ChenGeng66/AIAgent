package com.cg.gaiagent.chatmemory;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 基于 Redis 持久化的对话记忆
 * <p>
 * Key:   chat:memory:{conversationId}
 * Value: JSON 数组
 * TTL:   7 天自动过期
 */
@Slf4j
public class RedisChatMemory implements ChatMemory {

    private static final String KEY_PREFIX = "chat:memory:";
    private static final Duration TTL = Duration.ofDays(7);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public RedisChatMemory(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        List<Message> all = getOrCreateConversation(conversationId);
        all.addAll(messages);
        saveConversation(conversationId, all);
    }

    @Override
    public List<Message> get(String conversationId, int lastN) {
        List<Message> all = getOrCreateConversation(conversationId);
        return all.stream()
                .skip(Math.max(0, all.size() - lastN))
                .toList();
    }

    @Override
    public void clear(String conversationId) {
        redisTemplate.delete(KEY_PREFIX + conversationId);
        log.debug("清除对话记忆: conversationId={}", conversationId);
    }

    // ==================== 内部方法 ====================

    private List<Message> getOrCreateConversation(String conversationId) {
        String key = KEY_PREFIX + conversationId;
        String json = redisTemplate.opsForValue().get(key);
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Message>>() {});
        } catch (JsonProcessingException e) {
            log.warn("反序列化对话记忆失败: conversationId={}", conversationId, e);
            return new ArrayList<>();
        }
    }

    private void saveConversation(String conversationId, List<Message> messages) {
        String key = KEY_PREFIX + conversationId;
        try {
            String json = objectMapper.writeValueAsString(messages);
            redisTemplate.opsForValue().set(key, json, TTL);
            log.debug("保存对话记忆: conversationId={}, messageCount={}", conversationId, messages.size());
        } catch (JsonProcessingException e) {
            log.error("序列化对话记忆失败: conversationId={}", conversationId, e);
        }
    }
}
