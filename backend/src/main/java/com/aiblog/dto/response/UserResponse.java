package com.aiblog.dto.response;

import com.aiblog.entity.Users;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Long id;
    private String username;
    private String email;
    private String nickname;
    private String avatar;
    private String role;
    private Long createdAt;
    private Boolean enabled;

    public static UserResponse publicAuthor(Users user) {
        if (user == null) return null;
        return UserResponse.builder().id(user.getId()).username(user.getUsername())
                .nickname(user.getNickname()).avatar(user.getAvatar()).build();
    }

    // 从实体转换
    public static UserResponse fromEntity(Users user) {
        UserResponse response = new UserResponse();
        response.id = user.getId();
        response.username = user.getUsername();
        response.email = user.getEmail();
        response.enabled = user.isEnabled();
        response.nickname = user.getNickname();
        response.avatar = user.getAvatar();
        response.role = user.getRole().name();
        response.createdAt = user.getCreatedAt();
        return response;
    }
}