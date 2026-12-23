package com.aiblog.service;

import com.aiblog.dto.request.CommentCreateRequest;
import com.aiblog.dto.response.CommentResponse;
import com.aiblog.dto.response.UserResponse;
import com.aiblog.entity.Comments;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aiblog.entity.Posts;
import com.aiblog.entity.Users;
import com.aiblog.enums.Status;
import com.aiblog.exception.BusinessException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @since 2026-06-08
 */
public interface CommentsService extends IService<Comments> {

    CommentResponse createComment(Users author, CommentCreateRequest request);

    List<CommentResponse> getCommentsByPost(Long postId);

    void deleteComment(Long id, Users user);
}
