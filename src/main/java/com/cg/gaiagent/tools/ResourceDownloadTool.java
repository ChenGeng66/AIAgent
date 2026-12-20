package com.cg.gaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.http.HttpRequest;
import com.cg.gaiagent.constant.FileConstant;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Proxy;

public class ResourceDownloadTool {

    @Tool(description = "Download a resource from a given URL")
    public String downloadResource(@ToolParam(description = "URL of the resource to download") String url, @ToolParam(description = "Name of the file to save the downloaded resource") String fileName) {
        String fileDir = FileConstant.FILE_SAVE_DIR + "/download";
        String filePath = fileDir + "/" + fileName;
        try {
            // 创建目录
            FileUtil.mkdir(fileDir);
            // 走系统代理下载（境外资源直连会超时/403）
            HttpRequest req = HttpRequest.get(url).timeout(30000);
            String proxy = System.getenv("HTTPS_PROXY");
            if (proxy == null || proxy.isEmpty()) proxy = System.getenv("https_proxy");
            if (proxy != null && !proxy.isEmpty()) {
                String hostPort = proxy.replaceFirst("(?i)^https?://", "");
                int idx = hostPort.lastIndexOf(':');
                if (idx > 0) {
                    req.setProxy(new Proxy(Proxy.Type.HTTP,
                            new InetSocketAddress(hostPort.substring(0, idx),
                                    Integer.parseInt(hostPort.substring(idx + 1)))));
                }
            }
            byte[] bytes = req.execute().bodyBytes();
            if (bytes == null || bytes.length == 0) {
                return "Error downloading resource: empty content";
            }
            FileUtil.writeBytes(bytes, new File(filePath));
            return "Resource downloaded successfully to: " + filePath;
        } catch (Exception e) {
            return "Error downloading resource: " + e.getMessage();
        }
    }
}

