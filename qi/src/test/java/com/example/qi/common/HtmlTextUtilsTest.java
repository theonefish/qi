package com.example.qi.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 富文本空值判断的纯单元测试（无 Spring 上下文、无数据库）。
 * 该口径是发布校验的核心（5.2：剔除标签后必须有正文），前后端需保持一致。
 */
class HtmlTextUtilsTest {

    @Test
    void nullAndBlankInputsYieldBlankText() {
        assertEquals("", HtmlTextUtils.plainText(null));
        assertEquals("", HtmlTextUtils.plainText(""));
        assertEquals("", HtmlTextUtils.plainText("   "));
    }

    @Test
    void emptyEditorSkeletonCountsAsEmpty() {
        // wangeditor 空内容输出的典型壳标签：发布校验必须视为未填写
        assertFalse(HtmlTextUtils.hasText("<p><br></p>"));
        assertFalse(HtmlTextUtils.hasText("<p> </p><p><br/></p>"));
        // 纯 &nbsp; 实体不算正文（与后台前端 richHasText 口径一致）
        assertFalse(HtmlTextUtils.hasText("<p>&nbsp;</p>"));
        assertFalse(HtmlTextUtils.hasText("<p>&nbsp;&nbsp;</p><p><br></p>"));
    }

    @Test
    void realTextIsDetected() {
        assertTrue(HtmlTextUtils.hasText("<p>髹漆</p>"));
        assertTrue(HtmlTextUtils.hasText("纯文本内容"));
        assertTrue(HtmlTextUtils.hasText("<p>正文&nbsp;含空格实体</p>"));
    }

    @Test
    void plainTextStripsTagsAndTrims() {
        // 每个标签替换为一个空格（既有行为），首尾空白被 trim
        assertEquals("髹漆  漆器", HtmlTextUtils.plainText("<p>髹漆</p><p>漆器</p>"));
        assertEquals("首尾空白 已去除", HtmlTextUtils.plainText("  <b>首尾空白</b>已去除  "));
    }
}
