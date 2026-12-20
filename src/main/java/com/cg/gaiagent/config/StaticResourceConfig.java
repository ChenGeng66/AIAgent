package com.cg.gaiagent.config;

import com.cg.gaiagent.constant.FileConstant;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * 静态资源映射：把工具下载的图片暴露成可通过 URL 访问的资源，
 * 前端 Markdown 里用 ![](url) 即可直接显示。
 */
@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String dir = FileConstant.FILE_SAVE_DIR + File.separator + "download";
        // 确保目录存在，避免映射时报错
        new File(dir).mkdirs();
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + dir + File.separator);
    }
}
