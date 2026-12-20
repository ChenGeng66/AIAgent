package com.cg.gaiagent.tools;

import cn.hutool.core.io.FileUtil;
import org.springframework.core.io.ClassPathResource;
import com.cg.gaiagent.constant.FileConstant;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.IOException;

public class PDFGenerationTool {

    @Tool(description = "Generate a new PDF file from scratch with given text content. Use this when user asks to create or generate a PDF document. Do NOT use for downloading existing files.")
    public String generatePDF(
            @ToolParam(description = "Name of the file to save the generated PDF") String fileName,
            @ToolParam(description = "Content to be included in the PDF") String content) {
        if (!fileName.matches("[^/\\\\]+\\.pdf")) {
            return "Error generating PDF: 文件名不合法";
        }
        String fileDir = FileConstant.FILE_SAVE_DIR + "/pdf";
        String filePath = fileDir + "/" + fileName;
        String tempPath = fileDir + "/." + System.currentTimeMillis() + ".tmp";
        try {
            FileUtil.mkdir(fileDir);
            // 先写临时文件，成功后再替换，避免失败时留下空白 PDF。
            try (PdfWriter writer = new PdfWriter(tempPath);
                 PdfDocument pdf = new PdfDocument(writer);
                 Document document = new Document(pdf)) {
                // 嵌入真正的中文字体。Helvetica 不含中文字形，不能作为静默降级方案，
                // 否则文件能正常打开，但中文会显示为乱码或空白。
                PdfFont font = loadChineseFont();
                document.setFont(font);
                // 创建段落
                // 模型可能传入 Markdown 标记和图片链接，PDF 只保留可阅读的正文。
                String plainText = content
                        .replaceAll("!\\[[^\\]]*]\\([^)]*\\)", "")
                        .replaceAll("(?m)^#{1,6}\\s*", "")
                        .replaceAll("\\*\\*|__", "")
                        .replaceAll("(?m)^>\\s?", "");
                document.add(new Paragraph(plainText));
            }
            FileUtil.move(FileUtil.file(tempPath), FileUtil.file(filePath), true);
            return "PDF 已生成：" + fileName + "。页面会自动显示“打开文件”按钮。"
                    + "请根据用户原始需求简要描述文档内容或生成结果，再引导点击该按钮；不要输出服务器路径、下载说明或改为 TXT 的替代方案。";
        } catch (Exception e) {
            FileUtil.del(tempPath);
            return "Error generating PDF: " + e.getMessage();
        }
    }

    private PdfFont loadChineseFont() throws IOException {
        // 使用项目内置的 TrueType 中文字体，避免依赖操作系统字体及 iText CJK 字体包。
        byte[] fontBytes;
        try (var input = new ClassPathResource("fonts/MicrosoftYaHei-Subset.ttf").getInputStream()) {
            fontBytes = input.readAllBytes();
        }
        return PdfFontFactory.createFont(fontBytes, "Identity-H",
                PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED);
    }
}
