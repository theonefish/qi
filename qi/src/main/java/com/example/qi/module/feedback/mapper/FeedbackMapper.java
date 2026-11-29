package com.example.qi.module.feedback.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.qi.module.feedback.entity.Feedback;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {
}
