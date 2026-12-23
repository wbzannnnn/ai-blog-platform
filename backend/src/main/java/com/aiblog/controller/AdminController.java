package com.aiblog.controller;

import com.aiblog.dto.response.ApiResponse;
import com.aiblog.dto.response.PageResponse;
import com.aiblog.dto.response.PostResponse;
import com.aiblog.dto.response.UserResponse;
import com.aiblog.entity.Users;
import com.aiblog.service.PostService;
import com.aiblog.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.aiblog.exception.BusinessException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final PostService postService;

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        List<UserResponse> users = userService.loadAllUsers(page, size);
        long total = userService.countAllUsers();
        PageResponse<UserResponse> response = PageResponse.of(users, total, size);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        UserResponse user = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.success(user));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @AuthenticationPrincipal Users actor,
            @RequestBody Map<String, Object> request) {
        if (actor.getId().equals(id) && (Boolean.FALSE.equals(request.get("enabled"))
                || request.containsKey("role") && !"ADMIN".equals(request.get("role")))) {
            throw new BusinessException(409, "不能禁用自己或移除自己的管理员权限");
        }
        UserResponse user = userService.updateUserByAdmin(id, request);
        return ResponseEntity.ok(ApiResponse.success("用户更新成功", user));
    }

    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id,
            @AuthenticationPrincipal Users actor) {
        if (actor.getId().equals(id)) throw new BusinessException(409, "不能删除当前登录账号");
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("用户删除成功", null));
    }

    @GetMapping("/posts/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<PostResponse>>> getPendingPosts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        List<PostResponse> posts = postService.getPendingPosts(page, size);
        long total = postService.countPendingPosts();
        PageResponse<PostResponse> response = PageResponse.of(posts, total, size);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/posts/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PostResponse>> approvePost(@PathVariable Long id, @RequestParam Long version) {
        PostResponse post = postService.review(id, version, true, null);
        return ResponseEntity.ok(ApiResponse.success("文章审核通过", post));
    }

    @PostMapping("/posts/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PostResponse>> rejectPost(
            @PathVariable Long id,
            @RequestParam Long version, @RequestBody Map<String, String> request) {
        String reason = request.getOrDefault("reason", "内容不符合规范");
        PostResponse post = postService.review(id, version, false, reason);
        return ResponseEntity.ok(ApiResponse.success("文章已拒绝", post));
    }

    @DeleteMapping("/posts/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deletePost(
            @PathVariable Long id, @AuthenticationPrincipal Users admin) {
        postService.deletePost(id, admin);
        return ResponseEntity.ok(ApiResponse.success("文章删除成功", null));
    }
}
