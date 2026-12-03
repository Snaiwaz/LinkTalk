package com.yuki.userservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.yuki.userservice.model.dto.request.UpdateAvatarRequest;
import com.yuki.userservice.model.dto.request.UserLoginCodeRequest;
import com.yuki.userservice.model.dto.request.UserLoginPasswordRequest;
import com.yuki.userservice.model.dto.request.UserRegisterRequest;
import com.yuki.userservice.model.entity.User;
import com.yuki.userservice.model.vo.LoginAndRegisterResponse;
import com.yuki.userservice.model.vo.TokenResponse;
import com.yuki.userservice.model.vo.UploadUrlResponse;

public interface UserService extends IService<User> {
    void sendCaptcha(String targetEmail);
    
    LoginAndRegisterResponse register(UserRegisterRequest userRegisterRequest);
    
    LoginAndRegisterResponse loginPassword(UserLoginPasswordRequest userLoginPasswordRequest);
    
    LoginAndRegisterResponse loginCode(UserLoginCodeRequest userLoginCodeRequest);
    
    boolean logout(String userId);
    
    TokenResponse refreshToken(String refreshToken);
    
    String refreshUri(Long userId);
    
    UploadUrlResponse uploadUrl(String fileName) ;
    
    Boolean updateAvatar(UpdateAvatarRequest updateAvatarRequest);
}