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
 * 图片搜索工具（Pexels）：搜图后直接返回图片直链，服务端不再下载。
 * <p>
 * 为什么改成直链：
 * 1. Pexels 图片 CDN（images.pexels.com）国内可直连，浏览器能直接显示，无需服务端下载；
 * 2. 省去「下载 + 本地映射」耗时，以及境外图床 403/404 逐个重试的等待；
 * 3. 支持中文关键词，无需转英文。
 * <p>
 * 缓存：相同关键词 10 分钟内直接返回，避免重复请求。
 */
public class ImageSearchTool {

    private static final String PEXELS_API_URL = "https://api.pexels.com/v1/search";
    private static final int TIMEOUT_MS = 15000;
    private static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    private final String apiKey;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public ImageSearchTool(String apiKey) {
        this.apiKey = apiKey;
    }

    @Tool(description = "搜索图片。当用户想要某张图片/照片/头像/插图时调用本工具，传入图片主题关键词（中文或英文均可），" +
            "工具会返回可直接显示的图片链接。不要自己拼接图片 URL，也不要用其他工具下载图片。")
    public String searchImage(
            @ToolParam(description = "图片主题关键词，例如：蝴蝶、一只可爱的猫、广州塔、健康饮食") String keyword) {
        String key = keyword == null ? "" : keyword.trim();
        if (key.isEmpty()) {
            return "请告诉我你想搜索什么图片。";
        }

        // 1. 缓存命中直接返回
        CacheEntry hit = cache.get(key);
        if (hit != null && System.currentTimeMillis() - hit.time < CACHE_TTL_MS) {
            return hit.value;
        }

        try {
            Map<String, Object> params = new HashMap<>();
            params.put("query", key);
            params.put("per_page", 3);

            HttpRequest request = HttpRequest.get(PEXELS_API_URL)
                    .header("Authorization", apiKey)
                    .form(params)
                    .timeout(TIMEOUT_MS);
            applySystemProxy(request);
            String response = request.execute().body();

            JSONObject obj = JSONUtil.parseObj(response);
            JSONArray photos = obj.getJSONArray("photos");
            if (photos == null || photos.isEmpty()) {
                return "没有找到与「" + key + "」相关的图片。";
            }

            // 2. 取前 3 张的大图直链（large，约 940px 宽），拼成多张 Markdown 图片直接返回，不做下载
            StringBuilder sb = new StringBuilder("已为你找到「" + key + "」的图片：\n");
            int n = Math.min(3, photos.size());
            for (int i = 0; i < n; i++) {
                JSONObject src = photos.getJSONObject(i).getJSONObject("src");
                String url = src.getStr("large");
                if (url == null || url.isEmpty()) {
                    url = src.getStr("medium");
                }
                if (url == null || url.isEmpty()) {
                    continue;
                }
                sb.append("\n![").append(key).append(' ').append(i + 1).append("](").append(url).append(")\n");
            }
            String result = sb.toString();

            // 3. 写入缓存
            cache.put(key, new CacheEntry(result, System.currentTimeMillis()));
            return result;
        } catch (Exception e) {
            return "图片搜索暂时不可用（" + e.getMessage() + "），请稍后重试。";
        }
    }

    /**
     * 让请求走系统代理（读取 HTTPS_PROXY / https_proxy 环境变量）。
     * Hutool 不自动读取环境变量代理；Pexels 国内可直连，代理不可用时解析失败会退回直连。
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
            String hostPort = proxy.replaceFirst("(?i)^https?://", "");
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
