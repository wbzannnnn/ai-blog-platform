package com.aiblog.service;

import com.aiblog.entity.Comments;
import com.aiblog.entity.Likes;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aiblog.entity.Posts;
import com.aiblog.entity.Users;
import com.aiblog.exception.BusinessException;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @since 2026-06-08
 */
public interface LikesService extends IService<Likes> {
    void likePost(Users user, Long postId);

    void unlikePost(Users user, Long postId);

    void likeComment(Users user, Long commentId);

    void unlikeComment(Users user, Long commentId);

    boolean isPostLiked(Users user, Long postId);

    boolean isCommentLiked(Users user, Long commentId);

}
