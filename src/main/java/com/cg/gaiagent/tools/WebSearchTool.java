package com.cg.gaiagent.tools;
import cn.hutool.http.HttpRequest;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


/**
 * 网页搜索工具
 * <p>
 * 性能处理：
 * 1. 内存缓存：相同查询 10 分钟内直接返回，重复问题秒回；
 * 2. 精简返回：只保留 title / link / snippet 前 3 条，避免把 30KB+ 原始 JSON
 *    塞进模型上下文拖慢后续总结；
 * 3. 系统代理 + 超时降级：走系统代理避免境外直连超时，20 秒超时；
 *    失败时明确告知检索不可用并禁止模型编造事实，杜绝幻觉答案。
 */
public class WebSearchTool {

    private static final String SEARCH_API_URL = "https://www.searchapi.io/api/v1/search";
    // 跨境 API 延迟高，20s 超时；Hutool 走系统代理（与 curl 一致），避免直连境外被卡
    private static final int TIMEOUT_MS = 20000;
    private static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    private final String apiKey;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public WebSearchTool(String apiKey) {
        this.apiKey = apiKey;
    }

    @Tool(description = "Search for information from Baidu Search Engine")
    public String searchWeb(
            @ToolParam(description = "Search query keyword") String query) {
        String key = query == null ? "" : query.trim();

        // 1. 缓存命中直接返回
        CacheEntry hit = cache.get(key);
        if (hit != null && System.currentTimeMillis() - hit.time < CACHE_TTL_MS) {
            return hit.value;
        }

        try {
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("q", query);
            paramMap.put("api_key", apiKey);
            paramMap.put("engine", "baidu");

            // Hutool 不自动读取环境变量代理，显式套用系统代理（直连境外会超时）
            HttpRequest request = HttpRequest.get(SEARCH_API_URL)
                    .form(paramMap)
                    .timeout(TIMEOUT_MS);
            applySystemProxy(request);
            String response = request.execute().body();

            JSONObject jsonObject = JSONUtil.parseObj(response);
            JSONArray organicResults = jsonObject.getJSONArray("organic_results");
            if (organicResults == null || organicResults.isEmpty()) {
                return "没有找到相关结果。";
            }

            // 2. 精简为前 3 条的核心字段
            int n = Math.min(3, organicResults.size());
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) {
                JSONObject item = organicResults.getJSONObject(i);
                String title = item.getStr("title", "");
                String link = item.getStr("link", "");
                String snippet = item.getStr("snippet", "");
                sb.append(i + 1).append(". ").append(title).append('\n')
                        .append("   链接: ").append(link).append('\n')
                        .append("   摘要: ").append(snippet).append('\n');
            }
            String result = sb.toString();

            // 3. 写入缓存
            cache.put(key, new CacheEntry(result, System.currentTimeMillis()));
            return result;
        } catch (Exception e) {
            // 4. 超时/失败降级：明确告知检索失败，禁止模型编造具体事实（地址/数字/日期等）
            return "联网搜索暂时不可用（" + e.getMessage()
                    + "）。本次无法获取实时信息，请如实告知用户暂时查不到、建议稍后重试；"
                    + "严禁编造或猜测任何具体地址、数字、日期、名称等事实性信息。";
        }
    }

    /**
     * 让请求走系统代理（读取 HTTPS_PROXY / https_proxy 环境变量，形如 http://127.0.0.1:7890）。
     * Hutool 不自动读取环境变量代理，直连境外 searchapi.io 会超时。
     */
    private static void applySystemProxy(HttpRequest request) {
        String proxy = System.getenv("HTTPS_PROXY");
        if (proxy == null || proxy.isEmpty()) {
            proxy = System.getenv("https_proxy");
        }
        if (proxy == null || proxy.isEmpty()) {
            return;
        }
        try {
            // 去掉协议前缀，兼容 http:// 或 https://
            String hostPort = proxy.replaceFirst("^https?://", "");
            int idx = hostPort.lastIndexOf(':');
            if (idx <= 0) {
                return;
            }
            String host = hostPort.substring(0, idx);
            int port = Integer.parseInt(hostPort.substring(idx + 1));
            request.setProxy(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(host, port)));
        } catch (Exception ignored) {
            // 代理地址解析失败则退回直连，不影响主流程
        }
    }

    private static class CacheEntry {
        final String value;
        final long time;

        CacheEntry(String value, long time) {
            this.value = value;
            this.time = time;
        }
    }
}
