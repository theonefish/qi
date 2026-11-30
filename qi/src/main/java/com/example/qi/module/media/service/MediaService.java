package com.example.qi.module.media.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.qi.common.BusinessException;
import com.example.qi.module.media.entity.MediaAsset;
import com.example.qi.module.media.mapper.MediaAssetMapper;
import com.example.qi.storage.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 媒体资源服务（ADM-08）：上传保存元数据、分页查询、重命名与删除。
 */
@Service
@RequiredArgsConstructor
public class MediaService {

    private static final Set<String> IMAGE_EXT = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp");
    private static final Set<String> AUDIO_EXT = Set.of("mp3", "wav", "m4a");
    private static final Set<String> VIDEO_EXT = Set.of("mp4");

    /**
     * 不参与「当前内容引用」判定的表。
     * publish_record 存的是每次发布时刻的历史快照（只增不删），里面的图片地址代表过去用过的素材，
     * 不代表现在仍被使用；若纳入检查，任何发布过的图片都会永久无法删除。
     * behavior_event / admin_user 只存事件标识与账号名，不可能出现媒体地址，跳过以免大表全扫描。
     */
    private static final Set<String> NON_CONTENT_TABLES = Set.of("publish_record", "behavior_event", "admin_user");

    private final MediaAssetMapper mediaAssetMapper;
    private final FileStorageService fileStorageService;
    private final JdbcTemplate jdbcTemplate;

    public MediaAsset upload(MultipartFile file, String name, String source, String authorizationNote) {
        String url = fileStorageService.store(file);
        MediaAsset asset = new MediaAsset();
        asset.setName(clip(name == null || name.isBlank() ? extractFileName(file) : name, 100));
        asset.setUrl(url);
        asset.setMediaType(guessType(url));
        asset.setSource(clip(source, 200));
        asset.setAuthorizationNote(clip(authorizationNote, 200));
        asset.setFileSize(file.getSize());
        mediaAssetMapper.insert(asset);
        return asset;
    }

    /** 超长字段截断：上传表单未做长度约束时兜底，避免撞列宽返回 500 */
    private String clip(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    public Page<MediaAsset> page(long pageNum, long pageSize, String mediaType, String keyword) {
        return mediaAssetMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<MediaAsset>lambdaQuery()
                        .eq(mediaType != null && !mediaType.isBlank(), MediaAsset::getMediaType, mediaType)
                        .like(keyword != null && !keyword.isBlank(), MediaAsset::getName, keyword)
                        .orderByDesc(MediaAsset::getCreateTime));
    }

    public MediaAsset getById(Long id) {
        return mediaAssetMapper.selectById(id);
    }

    /**
     * 重命名媒体资源。只改展示名称，不动磁盘文件，因此不会影响已经引用该图片的内容。
     */
    public MediaAsset rename(Long id, String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessException("名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 100) {
            throw new BusinessException("名称不能超过 100 个字符");
        }
        MediaAsset asset = mediaAssetMapper.selectById(id);
        if (asset == null) {
            throw new BusinessException(404, "媒体资源不存在");
        }
        asset.setName(trimmed);
        mediaAssetMapper.updateById(asset);
        return asset;
    }

    /**
     * 删除媒体资源。先做全库引用检查，若仍被藏品、章节、纹饰等内容的图片字段或富文本引用，
     * 则拒绝删除，避免详情页出现坏图；确认无引用后再删除数据库记录和磁盘文件。
     */
    public void delete(Long id) {
        MediaAsset asset = mediaAssetMapper.selectById(id);
        if (asset == null) {
            throw new BusinessException(404, "媒体资源不存在");
        }
        if (isReferenced(asset.getUrl())) {
            throw new BusinessException("该资源正在被内容引用，请先在相关内容中移除后再删除");
        }
        mediaAssetMapper.deleteById(id);
        fileStorageService.deleteByUrl(asset.getUrl());
    }

    /**
     * 全库引用检查：扫描所有字符/文本字段是否包含该文件地址（富文本里的 img 也能覆盖）。
     * 表名、列名取自 information_schema，不来自用户输入；文件地址用参数占位符传入。
     */
    private boolean isReferenced(String fileUrl) {
        if (fileUrl == null || fileUrl.isBlank()) {
            return false;
        }
        String like = "%" + fileUrl + "%";
        List<String[]> columns = jdbcTemplate.query(
                "SELECT TABLE_NAME, COLUMN_NAME FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() "
                        + "AND DATA_TYPE IN ('varchar', 'char', 'text', 'mediumtext', 'longtext')",
                (rs, rowNum) -> new String[]{rs.getString(1), rs.getString(2)});
        for (String[] column : columns) {
            String table = column[0];
            String col = column[1];
            // 历史快照表与不含媒体地址的表不参与判定
            if (NON_CONTENT_TABLES.contains(table.toLowerCase(Locale.ROOT))) {
                continue;
            }
            // 跳过媒体表自身的地址列，否则会永远判定为“被引用”
            if ("media_asset".equalsIgnoreCase(table) && "url".equalsIgnoreCase(col)) {
                continue;
            }
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM `" + table + "` WHERE `" + col + "` LIKE ?", Integer.class, like);
            if (count != null && count > 0) {
                return true;
            }
        }
        return false;
    }

    private String extractFileName(MultipartFile file) {
        String original = file.getOriginalFilename();
        return original == null || original.isBlank() ? "未命名资源" : original;
    }

    private String guessType(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        String ext = dot < 0 ? "" : lower.substring(dot + 1);
        if (IMAGE_EXT.contains(ext)) {
            return "image";
        }
        if (AUDIO_EXT.contains(ext)) {
            return "audio";
        }
        if (VIDEO_EXT.contains(ext)) {
            return "video";
        }
        return "file";
    }
}
