package com.example.qi.storage;

import com.example.qi.common.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 本地磁盘存储实现（9.1）：文件按 yyyy/MM 目录存放，重命名为 UUID，
 * 扩展名走白名单（9.4 限制文件类型），不信任原始文件名。
 */
@Slf4j
@Service
public class LocalStorageServiceImpl implements FileStorageService {

    private static final Set<String> ALLOWED_EXT = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp",
            "mp3", "mp4", "wav", "m4a", "pdf");

    private static final Set<String> VIDEO_EXT = Set.of("mp4");

    /** 非视频单文件上限（与 spring.multipart.max-file-size 一致） */
    private static final long MAX_PLAIN_BYTES = 20L * 1024 * 1024;

    /** 视频上限（20MB 对演示 mp4 偏小，单独放宽） */
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;

    /** 魔数嗅探只需文件头前 12 字节（webp / wav 判断到第 11 字节） */
    private static final int MAGIC_HEAD_BYTES = 12;

    private static final String URL_PREFIX = "/files/";

    @Value("${file.storage-dir}")
    private String storageDir;

    @Override
    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件为空");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("不支持的文件类型：" + ext);
        }
        long maxBytes = VIDEO_EXT.contains(ext) ? MAX_VIDEO_BYTES : MAX_PLAIN_BYTES;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("文件超出大小上限（该类型最多 "
                    + (maxBytes / 1024 / 1024) + "MB）");
        }
        // 只读文件头做魔数校验，其余内容流式落盘：
        // 此前 getBytes() 把整个文件读进堆，100MB 视频并发上传时内存成倍增长
        byte[] head;
        try (var in = file.getInputStream()) {
            head = in.readNBytes(MAGIC_HEAD_BYTES);
        } catch (IOException e) {
            throw new BusinessException("文件读取失败，请重试");
        }
        verifyMagicBytes(ext, head);
        String relative = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"))
                + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path target = Paths.get(storageDir, relative);
            Files.createDirectories(target.getParent());
            try (var in = file.getInputStream(); var out = Files.newOutputStream(target)) {
                in.transferTo(out);
            }
        } catch (IOException e) {
            log.error("文件保存失败：{}", original, e);
            throw new BusinessException("文件保存失败，请稍后重试");
        }
        return URL_PREFIX + relative;
    }

    /**
     * 魔数嗅探：仅凭文件名扩展名可被改扩展名绕过，这里按声明类型校验文件头。
     * 校验不通过即拒绝，宁可误拒也不落任意内容。
     */
    private void verifyMagicBytes(String ext, byte[] b) {
        boolean ok = switch (ext) {
            case "jpg", "jpeg" -> b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
            case "png" -> b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
            case "gif" -> b.length >= 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8';
            case "bmp" -> b.length >= 2 && b[0] == 'B' && b[1] == 'M';
            case "webp" -> b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            case "wav" -> b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E';
            case "pdf" -> b.length >= 4 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F';
            case "mp3" -> b.length >= 3 && ((b[0] == 'I' && b[1] == 'D' && b[2] == '3')
                    || ((b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0));
            case "mp4", "m4a" -> b.length >= 8 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p';
            default -> false;
        };
        if (!ok) {
            throw new BusinessException("文件内容与声明类型不符，已拒绝");
        }
    }

    @Override
    public void deleteByUrl(String url) {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            return;
        }
        try {
            Files.deleteIfExists(Paths.get(storageDir, url.substring(URL_PREFIX.length())));
        } catch (IOException e) {
            log.warn("文件删除失败：{}", url, e);
        }
    }
}
