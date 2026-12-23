package com.aiblog.dto.request;

import com.aiblog.enums.Status;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PostCreateRequest {
    @NotBlank(message = "标题不能为空")
    @Size(max = 120)
    private String title;
    
    @NotNull(message = "请提供正文，草稿允许空字符串")
    @Size(max = 100000)
    private String content;
    
    @Size(max = 500)
    private String summary;           // 文章摘要
    @Size(max = 12)
    private List<@NotBlank @Size(max = 50) String> tags;        // 标签列表
    private Boolean isAiGenerated;    // 是否AI生成
    private Long updatedAt;
    private Status status;            // 发布状态
}