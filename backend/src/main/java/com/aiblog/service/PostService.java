package com.aiblog.service;

import com.aiblog.dto.request.PostCreateRequest;
import com.aiblog.dto.response.PostResponse;
import com.aiblog.entity.Posts;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aiblog.entity.Users;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @since 2026-06-08
 */
public interface PostService extends IService<Posts> {

    PostResponse createPost(Users author, PostCreateRequest request);

    PostResponse updatePost(Long id, Users author, PostCreateRequest request);

    PostResponse getPostById(Long id);

    List<PostResponse> getPublishedPosts(int page, int size);

    long countPublishedPosts();

    List<PostResponse> getPostsByAuthor(Long authorId, int page, int size);

    long countPostsByAuthor(Long authorId);

    List<PostResponse> searchPosts(String keyword, int page, int size);

    long countSearchPosts(String keyword);

    List<PostResponse> getPostsByTags(List<String> tags, int page, int size);

    List<PostResponse> getPendingPosts(int page, int size);

    long countPendingPosts();

    void deletePost(Long id, Users author);

    PostResponse getForEdit(Long id, Users author);

    PostResponse review(Long id, Long version, boolean approve, String reason);

    List<PostResponse> getLatestPosts();
}
