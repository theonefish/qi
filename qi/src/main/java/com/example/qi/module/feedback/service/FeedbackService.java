package com.example.qi.module.feedback.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.qi.common.BusinessException;
import com.example.qi.module.feedback.entity.Feedback;
import com.example.qi.module.feedback.mapper.FeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 意见反馈服务：访客提交/查询，管理员分页查看/回复/删除。
 * 提交校验：内容去空白后 10-1000 字，联系方式 ≤100（选填）。无频控（演示口径）。
 */
@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final FeedbackMapper feedbackMapper;

    /** 小程序反馈视图（不含 anonymousId） */
    public record AppFeedbackView(Long id, String content, String contact,
                                  String reply, Integer status,
                                  java.time.LocalDateTime createTime) {
    }

    public Long submit(String anonymousId, String contact, String content) {
        // 服务层再校验一次：DTO 注解只在控制器入口生效，这里与 visitor.checkAnonymous 口径保持一致
        if (anonymousId == null || anonymousId.isBlank()
                || anonymousId.length() > 64 || !anonymousId.matches("[0-9a-zA-Z_-]+")) {
            throw new BusinessException("匿名标识格式不正确");
        }
        String text = content == null ? "" : content.trim();
        if (text.length() < 10 || text.length() > 1000) {
            throw new BusinessException("反馈内容需在 10-1000 字之间");
        }
        Feedback f = new Feedback();
        f.setAnonymousId(anonymousId);
        f.setContact(contact == null ? null : contact.trim());
        f.setContent(text);
        f.setStatus(Feedback.STATUS_PENDING);
        feedbackMapper.insert(f);
        return f.getId();
    }

    /** 访客自己的反馈列表（含回复），时间倒序；上限 50 条防无界增长，完整记录后台可查 */
    public List<AppFeedbackView> listByAnonymous(String anonymousId) {
        return feedbackMapper.selectList(Wrappers.<Feedback>lambdaQuery()
                        .eq(Feedback::getAnonymousId, anonymousId)
                        .orderByDesc(Feedback::getCreateTime)
                        .orderByDesc(Feedback::getId)
                        .last("LIMIT 50")).stream()
                .map(f -> new AppFeedbackView(f.getId(), f.getContent(), f.getContact(),
                        f.getReply(), f.getStatus(), f.getCreateTime()))
                .toList();
    }

    public Page<Feedback> page(long pageNum, long pageSize, Integer status, String keyword) {
        return feedbackMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Feedback>lambdaQuery()
                        .eq(status != null, Feedback::getStatus, status)
                        .like(StringUtils.hasText(keyword), Feedback::getContent, keyword)
                        .orderByAsc(Feedback::getStatus)
                        .orderByDesc(Feedback::getCreateTime));
    }

    public void reply(Long id, String reply) {
        Feedback f = requireFeedback(id);
        String text = reply == null ? "" : reply.trim();
        if (!StringUtils.hasText(text) || text.length() > 500) {
            throw new BusinessException("回复内容需在 1-500 字之间");
        }
        f.setReply(text);
        f.setStatus(Feedback.STATUS_REPLIED);
        feedbackMapper.updateById(f);
    }

    public void remove(Long id) {
        requireFeedback(id);
        feedbackMapper.deleteById(id);
    }

    private Feedback requireFeedback(Long id) {
        Feedback f = feedbackMapper.selectById(id);
        if (f == null) {
            throw new BusinessException("反馈不存在");
        }
        return f;
    }
}
