package com.aiblog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.aiblog.dto.request.PostCreateRequest;
import com.aiblog.dto.response.PostResponse;
import com.aiblog.dto.response.TagResponse;
import com.aiblog.dto.response.UserResponse;
import com.aiblog.entity.Posts;
import com.aiblog.entity.Tags;
import com.aiblog.entity.Users;
import com.aiblog.enums.ModerationStatus;
import com.aiblog.enums.Status;
import com.aiblog.exception.BusinessException;
import com.aiblog.mapper.CommentsMapper;
import com.aiblog.mapper.PostsMapper;
import com.aiblog.mapper.TagsMapper;
import com.aiblog.mapper.UsersMapper;
import com.aiblog.service.PostService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.support.TransactionTemplate;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @since 2026-06-08
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PostServiceImpl extends ServiceImpl<PostsMapper, Posts> implements PostService {

    // 文章数据库操作Mapper
    private final PostsMapper postsMapper;
    // 标签数据库操作Mapper
    private final TagsMapper tagsMapper;
    // 评论数据库操作Mapper
    private final CommentsMapper commentMapper;
    // 用户数据库操作Mapper
    private final UsersMapper userMapper;
    // AI服务（内容审核、生成）
    private final AiService aiService;

    /**
     * 实体转换工具方法：Posts → PostResponse
     * 封装作者信息、标签列表、评论数量，返回给前端使用
     */
    private PostResponse toPostResponse(Posts post) {
        // 查询文章作者信息
        Users author = userMapper.selectById(post.getAuthorId());
        // 转换为用户响应DTO，空值处理
        UserResponse authorResponse = UserResponse.publicAuthor(author);
        // 查询文章关联的所有标签
        List<Tags> tags = postsMapper.selectTagsByPostId(post.getId());
        // 标签实体转换为响应DTO
        List<TagResponse> tagResponses = tags.stream().map(TagResponse::fromEntity).toList();
        // 查询当前文章的评论总数
        long commentCount = commentMapper.countByPostId(post.getId());
        // 组装并返回最终响应对象
        return PostResponse.fromEntity(post, authorResponse, tagResponses, commentCount);
    }

    private final TransactionTemplate transactions;

    // 外部模型调用放在事务外，保存时重新校验版本与归属。
    @Override
    public PostResponse createPost(Users author, PostCreateRequest request) {
        return saveArticle(null, author, request);
    }

    @Override
    public PostResponse updatePost(Long id, Users author, PostCreateRequest request) {
        Posts current = editable(id, author);
        checkVersion(current, request.getUpdatedAt());
        return saveArticle(id, author, request);
    }

    private PostResponse saveArticle(Long id, Users author, PostCreateRequest request) {
        Status status = request.getStatus() == null ? Status.DRAFT : request.getStatus();
        // 兼容旧客户端的发布请求，同样进入审核队列。
        if (status == Status.PUBLISHED) status = Status.PENDING_REVIEW;
        if (status == Status.ARCHIVED && id == null) throw new BusinessException(400, "新文章不能直接归档");
        if (status == Status.PENDING_REVIEW && request.getContent().isBlank()) {
            throw new BusinessException(400, "提交审核前请填写正文");
        }
        final Status target = status;
        AiService.ModerationResult review = target == Status.PENDING_REVIEW
                ? aiService.moderateContent(request.getTitle() + "\n" + Objects.toString(request.getSummary(), "")
                        + "\n" + request.getContent()) : null;
        return transactions.execute(tx -> {
            Posts post = id == null ? Posts.builder().authorId(author.getId()).build() : postsMapper.lockPost(id);
            if (id != null) {
                requireOwner(post, author);
                checkVersion(post, request.getUpdatedAt());
            }
            post.setTitle(request.getTitle().strip());
            post.setContent(request.getContent());
            post.setSummary(Objects.toString(request.getSummary(), ""));
            post.setIsAiGenerated(Boolean.TRUE.equals(request.getIsAiGenerated()));
            post.setStatus(target);
            post.setModerationStatus(ModerationStatus.PENDING);
            post.setModerationResult(review == null ? "" : review.reason());
            post.setUpdatedAt(Math.max(System.currentTimeMillis(), post.getUpdatedAt() + 1));
            if (id == null) postsMapper.insert(post);
            else postsMapper.updateById(post);

            if (request.getTags() != null) {
                postsMapper.deletePostTagsByPostId(post.getId());
                Set<Long> linked = new HashSet<>();
                for (String name : request.getTags().stream().map(String::strip).distinct().sorted().toList()) {
                    tagsMapper.ensureTag(name, System.currentTimeMillis());
                    Tags tag = tagsMapper.findByName(name).orElseThrow();
                    if (linked.add(tag.getId())) postsMapper.insertPostTag(post.getId(), tag.getId());
                }
            }
            return toPostResponse(post);
        });
    }

    private void checkVersion(Posts post, Long version) {
        if (!Objects.equals(post.getUpdatedAt(), version)) {
            throw new BusinessException(409, "文章已变更，请刷新后重试");
        }
    }

    private void requireOwner(Posts post, Users author) {
        if (post == null || !post.getAuthorId().equals(author.getId())) {
            throw new BusinessException(404, "文章不存在");
        }
    }

    private Posts editable(Long id, Users author) {
        Posts post = postsMapper.selectById(id);
        requireOwner(post, author);
        return post;
    }

    @Override
    public PostResponse getForEdit(Long id, Users author) {
        return toPostResponse(editable(id, author));
    }

    @Override
    @Transactional
    public PostResponse getPostById(Long id) {
        if (postsMapper.recordView(id) != 1) throw new BusinessException(404, "文章不存在");
        return toPostResponse(postsMapper.selectById(id));
    }

    private List<PostResponse> page(Long authorId, Status status, String keyword, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new BusinessException(400, "页码或每页数量无效");
        List<Posts> rows = postsMapper.page(authorId, status, keyword, (long) page * size, size);
        if (rows.isEmpty()) return List.of();
        var authors = userMapper.selectByIds(rows.stream().map(Posts::getAuthorId).distinct().toList())
                .stream().collect(Collectors.toMap(Users::getId, UserResponse::publicAuthor));
        var tags = postsMapper.tagsForPosts(rows.stream().map(Posts::getId).toList()).stream()
                .collect(Collectors.groupingBy(PostsMapper.PostTag::getPostId,
                        Collectors.mapping(TagResponse::fromEntity, Collectors.toList())));
        return rows.stream().map(post -> PostResponse.fromEntity(post, authors.get(post.getAuthorId()),
                tags.getOrDefault(post.getId(), List.of()), post.getCommentCount())).toList();
    }

    @Override
    public List<PostResponse> getPublishedPosts(int page, int size) {
        return page(null, Status.PUBLISHED, null, page, size);
    }

    @Override
    public long countPublishedPosts() {
        return postsMapper.countByStatus(Status.PUBLISHED);
    }

    @Override
    public List<PostResponse> getPostsByAuthor(Long authorId, int page, int size) {
        return page(authorId, null, null, page, size);
    }

    @Override
    public long countPostsByAuthor(Long authorId) {
        return postsMapper.selectCount(new LambdaQueryWrapper<Posts>().eq(Posts::getAuthorId, authorId));
    }

    @Override
    public List<PostResponse> searchPosts(String keyword, int page, int size) {
        return page(null, Status.PUBLISHED, keyword, page, size);
    }

    @Override
    public long countSearchPosts(String keyword) {
        return postsMapper.countByKeyword(Status.PUBLISHED, keyword);
    }

    /**
     * 根据标签列表查询文章（自动去重）
     */
    @Override
    public List<PostResponse> getPostsByTags(List<String> tags, int page, int size) {
        List<Posts> allPosts = new ArrayList<>();
        for (String tagName : tags) {
            List<Posts> tagPosts = postsMapper.findByTagName(Status.PUBLISHED, tagName);
            allPosts.addAll(tagPosts);
        }
        // 去重
        allPosts = allPosts.stream().distinct().collect(Collectors.toList());

        int start = page * size;
        if (start >= allPosts.size()) {
            return new ArrayList<>();
        }
        int end = Math.min(start + size, allPosts.size());
        return allPosts.subList(start, end).stream().map(this::toPostResponse).collect(Collectors.toList());
    }

    /**
     * 分页查询待审核文章
     */
    @Override
    public List<PostResponse> getPendingPosts(int page, int size) {
        return page(null, Status.PENDING_REVIEW, null, page, size);
    }

    @Override
    public long countPendingPosts() {
        return postsMapper.countByStatus(Status.PENDING_REVIEW);
    }

    /**
     * 删除文章（权限校验）
     * 先删标签关联，再删文章
     */
    @Override
    @Transactional
    public void deletePost(Long id, Users author) {
        Posts post = postsMapper.lockPost(id);
        if (post == null) {
            throw new BusinessException(404, "文章不存在");
        }

        // 权限校验
        if (!post.getAuthorId().equals(author.getId()) && !author.getRole().equals(Users.Role.ADMIN)) {
            throw new BusinessException(403, "无权删除此文章");
        }

        // 删除关联标签
        postsMapper.deletePostTagsByPostId(id);
        // 删除文章
        postsMapper.deleteById(id);
        log.info("文章删除成功: {}", id);
    }

    @Override
    @Transactional
    public PostResponse review(Long id, Long version, boolean approve, String reason) {
        Posts post = postsMapper.lockPost(id);
        if (post == null) throw new BusinessException(404, "文章不存在");
        if (post.getStatus() != Status.PENDING_REVIEW) throw new BusinessException(409, "文章不在待审核队列");
        checkVersion(post, version);
        if (!approve && (reason == null || reason.isBlank() || reason.length() > 500)) {
            throw new BusinessException(400, "请填写 1 至 500 字的退回原因");
        }
        post.setStatus(approve ? Status.PUBLISHED : Status.DRAFT);
        post.setModerationStatus(approve ? ModerationStatus.APPROVED : ModerationStatus.REJECTED);
        post.setModerationResult(approve ? "审核通过" : reason.strip());
        post.setUpdatedAt(Math.max(System.currentTimeMillis(), post.getUpdatedAt() + 1));
        postsMapper.updateById(post);
        return toPostResponse(post);
    }

    @Override
    public List<PostResponse> getLatestPosts() {
        return getPublishedPosts(0, 10);
    }
}
