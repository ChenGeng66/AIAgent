package com.cg.gaiagent.tools;

import cn.hutool.http.HttpRequest;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;

public class WebScrapingTool {

    @Tool(description = "Scrape the content of a web page")
    public String scrapeWebPage(@ToolParam(description = "URL of the web page to scrape") String url) {
        try {
            // 走系统代理抓取（Jsoup 直连境外站点会被 401/超时拒绝）
            HttpRequest req = HttpRequest.get(url).timeout(20000);
            String proxy = System.getenv("HTTPS_PROXY");
            if (proxy == null || proxy.isEmpty()) {
                proxy = System.getenv("https_proxy");
            }
            if (proxy != null && !proxy.isEmpty()) {
                String hostPort = proxy.replaceFirst("(?i)^https?://", "");
                int idx = hostPort.lastIndexOf(':');
                if (idx > 0) {
                    req.setProxy(new Proxy(Proxy.Type.HTTP,
                            new InetSocketAddress(hostPort.substring(0, idx),
                                    Integer.parseInt(hostPort.substring(idx + 1)))));
                }
            }
            String html = req.execute().body();
            Document doc = Jsoup.parse(html);
            // 只返回正文文本，避免整页 HTML 塞满模型上下文
            String text = doc.body() != null ? doc.body().text() : "";
            return text.length() > 8000 ? text.substring(0, 8000) : text;
        } catch (Exception e) {
            return "Error scraping web page: " + e.getMessage();
        }
    }
}

