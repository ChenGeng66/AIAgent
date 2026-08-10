package com.cg.gaiagent.chatmemory;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import lombok.extern.slf4j.Slf4j;
import org.objenesis.strategy.StdInstantiatorStrategy;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 基于 Redis 持久化的对话记忆（Kryo 二进制序列化）
 * <p>
 * Key:   chat:memory:{conversationId}
 * Value: Base64(Kryo 序列化后的字节数组)
 * TTL:   7 天自动过期
 */
@Slf4j
public class RedisChatMemory implements ChatMemory {

    private static final String KEY_PREFIX = "chat:memory:";
    private static final Duration TTL = Duration.ofDays(7);

    private static final Kryo kryo = new Kryo();

    static {
        kryo.setRegistrationRequired(false);
        kryo.setInstantiatorStrategy(new StdInstantiatorStrategy());
    }

    private final StringRedisTemplate redisTemplate;

    public RedisChatMemory(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        try {
            List<Message> all = getOrCreateConversation(conversationId);
            all.addAll(messages);
            saveConversation(conversationId, all);
        } catch (Exception e) {
            log.warn("Redis 不可用，对话记忆未保存: {}", e.getMessage());
        }
    }

    @Override
    public List<Message> get(String conversationId, int lastN) {
        try {
            List<Message> all = getOrCreateConversation(conversationId);
            return all.stream()
                    .skip(Math.max(0, all.size() - lastN))
                    .toList();
        } catch (Exception e) {
            log.warn("Redis 不可用，无法读取对话记忆: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public void clear(String conversationId) {
        redisTemplate.delete(KEY_PREFIX + conversationId);
        log.debug("清除对话记忆: conversationId={}", conversationId);
    }

    // ==================== 内部方法 ====================

    @SuppressWarnings("unchecked")
    private List<Message> getOrCreateConversation(String conversationId) {
        String key = KEY_PREFIX + conversationId;
        String base64 = redisTemplate.opsForValue().get(key);
        if (base64 == null || base64.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            byte[] data = Base64.getDecoder().decode(base64);
            try (Input input = new Input(new ByteArrayInputStream(data))) {
                return (List<Message>) kryo.readObject(input, ArrayList.class);
            }
        } catch (Exception e) {
            log.warn("反序列化对话记忆失败: conversationId={}", conversationId, e);
            return new ArrayList<>();
        }
    }

    private void saveConversation(String conversationId, List<Message> messages) {
        String key = KEY_PREFIX + conversationId;
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (Output output = new Output(baos)) {
                kryo.writeObject(output, messages);
            }
            String base64 = Base64.getEncoder().encodeToString(baos.toByteArray());
            redisTemplate.opsForValue().set(key, base64, TTL);
            log.debug("保存对话记忆: conversationId={}, messageCount={}", conversationId, messages.size());
        } catch (Exception e) {
            log.error("序列化对话记忆失败: conversationId={}", conversationId, e);
        }
    }
}
