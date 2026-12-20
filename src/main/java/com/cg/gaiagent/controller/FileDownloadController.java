package com.cg.gaiagent.controller;

import com.cg.gaiagent.constant.FileConstant;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * 下载智能体生成的文件。只允许从固定目录读取，避免路径穿越。
 */
@RestController
@RequestMapping("/files")
public class FileDownloadController {

    private static final Path PDF_DIR = Path.of(FileConstant.FILE_SAVE_DIR, "pdf").toAbsolutePath().normalize();
    private static final Path FILE_DIR = Path.of(FileConstant.FILE_SAVE_DIR, "file").toAbsolutePath().normalize();

    @GetMapping("/recent")
    public List<String> recentFiles(@RequestParam long since) {
        try (var paths = Stream.of(PDF_DIR, FILE_DIR).flatMap(dir -> {
            try {
                return Files.list(dir);
            } catch (Exception e) {
                return Stream.empty();
            }
        })) {
            // 必须在关闭目录流之前完成收集，否则终态操作会抛出 source already consumed or closed。
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().matches(".*\\.(pdf|txt)"))
                    .filter(path -> path.toFile().lastModified() >= since)
                    .sorted((a, b) -> Long.compare(b.toFile().lastModified(), a.toFile().lastModified()))
                    .map(path -> path.getFileName().toString())
                    .distinct()
                    .limit(20)
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(
            @RequestParam String fileName,
            @RequestParam(defaultValue = "false") boolean inline) {
        if (!fileName.matches("[^/\\\\]+\\.(pdf|txt)")) {
            return ResponseEntity.badRequest().build();
        }

        Path dir = fileName.toLowerCase().endsWith(".pdf") ? PDF_DIR : FILE_DIR;
        Path filePath = dir.resolve(fileName).normalize();
        if (!filePath.getParent().equals(dir) || !Files.isRegularFile(filePath) || !Files.isReadable(filePath)) {
            return ResponseEntity.notFound().build();
        }

        MediaType mediaType = fileName.toLowerCase().endsWith(".pdf")
                ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("text/plain;charset=UTF-8");
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(fileName, StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(filePath.toFile().length())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(filePath));
    }
}
