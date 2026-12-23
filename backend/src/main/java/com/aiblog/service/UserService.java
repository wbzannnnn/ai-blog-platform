package com.aiblog.service;

import com.aiblog.dto.request.LoginRequest;
import com.aiblog.dto.request.RegisterRequest;
import com.aiblog.dto.response.LoginResponse;
import com.aiblog.dto.response.UserResponse;
import com.aiblog.entity.Users;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;
import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @since 2026-06-08
 */
public interface UserService extends IService<Users>, UserDetailsService {
    UserResponse register(RegisterRequest request);
    LoginResponse login(LoginRequest request);
    UserResponse getCurrentUser(Users user);
    UserResponse getUserById(Long id);
    UserResponse updateUser(Long id, RegisterRequest request);
    void deleteUser(Long id);
    List<UserResponse> loadAllUsers(int page, int size);
    long countAllUsers();
    UserResponse updateUserByAdmin(Long id, Map<String, Object> request);
}
