package com.aiblog.service.impl;

import com.aiblog.dto.request.CommentCreateRequest;
import com.aiblog.dto.response.CommentResponse;
import com.aiblog.dto.response.UserResponse;
import com.aiblog.entity.Comments;
import com.aiblog.entity.Posts;
import com.aiblog.entity.Users;
import com.aiblog.enums.Status;
import com.aiblog.exception.BusinessException;
import com.aiblog.mapper.CommentsMapper;
import com.aiblog.mapper.PostsMapper;
import com.aiblog.mapper.UsersMapper;
import com.aiblog.service.CommentsService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @since 2026-06-08
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommentsServiceImpl extends ServiceImpl<CommentsMapper, Comments> implements CommentsService {
    private final CommentsMapper commentMapper;
    private final PostsMapper postMapper;
    private final UsersMapper userMapper;

    /**
     * 创建评论（发布评论）
     * @param author  当前登录的用户（评论发布者）
     * @param request 前端传递的评论参数
     * @return 封装好的评论响应对象
     */
    @Transactional  // 开启事务，保证数据一致性
    @Override
    public CommentResponse createComment(Users author, CommentCreateRequest request) {
        // 1. 根据文章ID查询文章是否存在
        Posts post = postMapper.lockPost(request.getPostId());
        if (post == null) {
            // 文章不存在，抛出业务异常
            throw new BusinessException(404, "文章不存在");
        }

        // 2. 只有已发布的文章才能评论
        if (post.getStatus() != Status.PUBLISHED) {
            throw new BusinessException(400, "只能对已发布的文章评论");
        }

        // 3. 如果是回复评论（parentId 不为空），校验父评论是否存在
        Comments parent = null;
        if (request.getParentId() != null) {
            parent = commentMapper.lockComment(request.getParentId());
            if (parent == null || !request.getPostId().equals(parent.getPostId())) {
                throw new BusinessException(404, "父评论不存在");
            }
            int depth = 1;
            while (parent.getParentId() != null) {
                if (++depth >= 12) throw new BusinessException(400, "回复层级已达上限，请另起一条评论");
                parent = commentMapper.selectById(parent.getParentId());
                if (parent == null || !request.getPostId().equals(parent.getPostId()))
                    throw new BusinessException(404, "父评论不存在");
            }
        }

        // 4. 使用建造者模式构建评论实体对象
        Comments comment = Comments.builder()
                .content(request.getContent())        // 评论内容
                .postId(request.getPostId())          // 所属文章ID
                .authorId(author.getId())             // 评论作者ID
                .parentId(request.getParentId())      // 父评论ID（可为空）
                .likeCount(0)                         // 初始点赞数为0
                .createdAt(System.currentTimeMillis()) // 创建时间戳
                .updatedAt(System.currentTimeMillis()) // 更新时间戳
                .build();

        // 5. 插入数据库
        commentMapper.insert(comment);

        // 打印日志
        log.info("评论创建成功: {}", comment.getId());

        // 6. 转换为前端需要的响应格式并返回
        return CommentResponse.fromEntity(comment, UserResponse.publicAuthor(author));
    }

    /**
     * 根据文章ID查询该文章下的所有评论（含嵌套回复）
     * @param postId 文章ID
     * @return 评论响应列表（树形结构，含 replies）
     */
    @Override
    public List<CommentResponse> getCommentsByPost(Long postId) {
        Posts post = postMapper.selectById(postId);
        if (post == null || post.getStatus() != Status.PUBLISHED) {
            throw new BusinessException(404, "文章不存在");
        }
        List<Comments> rows = commentMapper.findForPost(postId);
        if (rows.isEmpty()) return List.of();
        var authors = userMapper.selectByIds(rows.stream().map(Comments::getAuthorId).distinct().toList())
                .stream().collect(Collectors.toMap(Users::getId, UserResponse::publicAuthor));
        var nodes = new java.util.LinkedHashMap<Long, CommentResponse>();
        for (Comments row : rows) {
            var node = CommentResponse.fromEntity(row, authors.get(row.getAuthorId()));
            node.setReplies(new java.util.ArrayList<>());
            nodes.put(node.getId(), node);
        }
        List<CommentResponse> roots = new java.util.ArrayList<>();
        for (var node : nodes.values()) {
            var parent = nodes.get(node.getParentId());
            if (parent == null) roots.add(node);
            else parent.getReplies().add(node);
        }
        java.util.Collections.reverse(roots);
        return roots;
    }

    /**
     * 删除评论
     * 权限控制：只能删除自己的评论 或 管理员可删任意评论
     * @param id   要删除的评论ID
     * @param user 当前登录用户
     */
    @Transactional  // 开启事务
    @Override
    public void deleteComment(Long id, Users user) {
        // 1. 查询要删除的评论是否存在
        Comments comment = commentMapper.selectById(id);
        if (comment == null) {
            throw new BusinessException(404, "评论不存在");
        }

        // 2. 权限校验：不是作者 且 不是管理员 → 无权删除
        if (!comment.getAuthorId().equals(user.getId()) && !user.getRole().equals(Users.Role.ADMIN)) {
            throw new BusinessException(403, "无权删除此评论");
        }

        // 3. 执行删除
        commentMapper.deleteById(id);
        log.info("评论删除成功: {}", id);
    }
}
