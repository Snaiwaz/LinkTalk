package com.yuki.userservice.service.impl;

import com.yuki.userservice.constant.UserConstant;
import com.yuki.common.constant.CommonConstant;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Snowflake;
import cn.hutool.core.util.IdUtil;
import com.yuki.userservice.loadbalancer.NettyServiceLocator;
import com.yuki.userservice.model.dto.request.UpdateAvatarRequest;
import com.yuki.userservice.model.vo.TokenResponse;
import com.yuki.userservice.model.vo.UploadUrlResponse;
import com.yuki.common.utils.JwtUtil;
import com.yuki.userservice.utils.OssUtils;
import io.jsonwebtoken.Claims;
import io.micrometer.common.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import com.yuki.common.common.ErrorCode;
import com.yuki.common.exception.ThrowUtils;
import com.yuki.userservice.mapper.UserMapper;
import com.yuki.userservice.model.dto.request.UserLoginCodeRequest;
import com.yuki.userservice.model.dto.request.UserLoginPasswordRequest;
import com.yuki.userservice.model.dto.request.UserRegisterRequest;
import com.yuki.userservice.model.entity.User;
import com.yuki.userservice.model.vo.LoginAndRegisterResponse;
import com.yuki.userservice.service.UserService;
import com.yuki.userservice.utils.EmailUtil;
import com.yuki.userservice.utils.RandomCodeUtil;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.DigestUtils;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    @Resource
    private JwtUtil jwtUtil;

    @Value("${security.password.salt:${PASSWORD_SALT}}")
    private String passwordSalt;

    @Resource
    private EmailUtil emailUtil;
    
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    
    @Resource
    private NettyServiceLocator serviceInstanceUtil;
    
    @Override
    public void sendCaptcha(String targetEmail) {
        // 检查是否在5分钟内已发送验证码
        String existingCode = stringRedisTemplate.opsForValue().get(targetEmail);
        
        ThrowUtils.throwIf(StringUtils.isNotBlank(existingCode), ErrorCode.LOGIN_ERROR_CODE);
        
        String randomCode = RandomCodeUtil.getRandomCode();
        emailUtil.sendEmail(targetEmail, randomCode);
        stringRedisTemplate.opsForValue().set(targetEmail, randomCode, UserConstant.CAPTCHA_EXPIRE_TIME, TimeUnit.MINUTES);
    }
    
    @Override
    public LoginAndRegisterResponse register(UserRegisterRequest userRegisterRequest) {
        
        String email = userRegisterRequest.getEmail();
        String code = userRegisterRequest.getCode();
        // 验证验证码是否正确
        String redisCode = stringRedisTemplate.opsForValue().get(email);
        ThrowUtils.throwIf(StringUtils.isBlank(redisCode) || !redisCode.equals(code), ErrorCode.LOGIN_ERROR_CODE);
        
        // 验证用户账户是否已经注册
        ThrowUtils.throwIf(getUser(email) != null, ErrorCode.USER_ALREADY_EXISTS);
        
        // 判断两次密码是否相同
        ThrowUtils.throwIf(!userRegisterRequest.getPassword().equals(userRegisterRequest.getConfirmPassword()), ErrorCode.LOGIN_ERROR);
        
        // 生成密码
        String password = userRegisterRequest.getPassword();
        String encryptedPassword = DigestUtils.md5DigestAsHex((passwordSalt + password).getBytes());
        
        LoginAndRegisterResponse loginAndRegisterResponse = new LoginAndRegisterResponse();
        
        // 使用 synchronized 关键字保证并发安全
        synchronized (email.intern()) {
            Snowflake snowflake = IdUtil.getSnowflake(UserConstant.WORKER_ID, UserConstant.DATA_CENTER_ID);
            User newUser = new User();
            newUser.setUserId(snowflake.nextId());
            newUser.setEmail(email);
            newUser.setNickname(userRegisterRequest.getNickname());
            newUser.setPassword(encryptedPassword);
            boolean saveUser = this.save(newUser);
            ThrowUtils.throwIf(!saveUser, ErrorCode.USER_ALREADY_EXISTS);
            BeanUtil.copyProperties(getUser(email), loginAndRegisterResponse);
        }
        
        // 注册结束，删除注册所用的验证码
        stringRedisTemplate.delete(email);
        
        return createJwt(loginAndRegisterResponse);
    }
    
    private User getUser(String email) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("email", email);
        return this.getOne(queryWrapper);
    }
    
    @Override
    public LoginAndRegisterResponse loginPassword(UserLoginPasswordRequest userLoginPasswordRequest) {
        
        String email = userLoginPasswordRequest.getEmail();
        String password = userLoginPasswordRequest.getPassword();
        
        // 验证邮箱是否存在
        User user = getUser(email);
        ThrowUtils.throwIf(user == null, ErrorCode.USER_NOT_EXISTS);
        
        // 验证密码
        String encryptedPassword = DigestUtils.md5DigestAsHex((passwordSalt + password).getBytes());
        ThrowUtils.throwIf(!encryptedPassword.equals(user.getPassword()), ErrorCode.LOGIN_ERROR);
    
        LoginAndRegisterResponse loginAndRegisterResponse = new LoginAndRegisterResponse();
        BeanUtil.copyProperties(user, loginAndRegisterResponse);
        
        return createJwt(loginAndRegisterResponse);
    }
    
    @Override
    public LoginAndRegisterResponse loginCode(UserLoginCodeRequest userLoginCodeRequest) {
        
        String email = userLoginCodeRequest.getEmail();
        String code = userLoginCodeRequest.getCode();
        
        // 校检验证码
        String redisCode = stringRedisTemplate.opsForValue().get(email);
        ThrowUtils.throwIf(StringUtils.isBlank(redisCode) || !redisCode.equals(code), ErrorCode.LOGIN_ERROR_CODE);
        
        // 验证邮箱是否存在
        User user = getUser(email);
        ThrowUtils.throwIf(user == null, ErrorCode.USER_NOT_EXISTS);
        
        // 删除redis保存的验证码
        stringRedisTemplate.delete(email);
        
        LoginAndRegisterResponse loginAndRegisterResponse = new LoginAndRegisterResponse();
        BeanUtil.copyProperties(user, loginAndRegisterResponse);
        
        return createJwt(loginAndRegisterResponse);
        
    }
    
    @Override
    public boolean logout(String userId) {
        stringRedisTemplate.delete(CommonConstant.ACCESS_TOKEN_PREFIX + userId);
        stringRedisTemplate.delete(CommonConstant.REFRESH_TOKEN_PREFIX + userId);
        return true;
    }
    
    @Override
    public TokenResponse refreshToken(String refreshToken) {
        // 1. 解析传入的 Refresh Token
        Claims claims = jwtUtil.parse(refreshToken);
        ThrowUtils.throwIf(claims == null, ErrorCode.TOKEN_INVALID, "凭证已失效，请重新登录");
        
        
        // 2. 从载荷中安全获取 userId
        String userId = claims.getSubject();
        
        // 3. 校验 Redis，防止 Token 撤销攻击（实现单设备登录的关键）
        String redisRefreshToken = stringRedisTemplate.opsForValue().get(CommonConstant.REFRESH_TOKEN_PREFIX + userId);
        ThrowUtils.throwIf(!refreshToken.equals(redisRefreshToken), ErrorCode.TOKEN_INVALID, "凭证已过期或在其他地方登录");
        
        
        // 4. 生成新的一对 Token
        String newAccessToken = jwtUtil.generate(userId, CommonConstant.ACCESS_TOKEN_EXPIRE_TIME, CommonConstant.ACCESS_TOKEN_UNIT);
        String newRefreshToken = jwtUtil.generate(userId, CommonConstant.REFRESH_TOKEN_EXPIRE_TIME, CommonConstant.REFRESH_TOKEN_UNIT);
        
        // 5. 更新 Redis
        stringRedisTemplate.opsForValue().set(CommonConstant.ACCESS_TOKEN_PREFIX + userId, newAccessToken, CommonConstant.ACCESS_TOKEN_EXPIRE_TIME, CommonConstant.ACCESS_TOKEN_UNIT);
        stringRedisTemplate.opsForValue().set(CommonConstant.REFRESH_TOKEN_PREFIX + userId, newRefreshToken, CommonConstant.REFRESH_TOKEN_EXPIRE_TIME, CommonConstant.REFRESH_TOKEN_UNIT);
        return TokenResponse.builder().accessToken(newAccessToken).refreshToken(newRefreshToken).build();
    }
    
    // 实现断线重连
    @Override
    public String refreshUri(Long userId) {
        return serviceInstanceUtil.getServiceInstance(String.valueOf(userId));
    }

    @Resource
    private OssUtils ossUtils;
    
    @Override
    public UploadUrlResponse uploadUrl(String fileName) {
        UploadUrlResponse uploadUrlResponse = new UploadUrlResponse();
        uploadUrlResponse.setUploadUrl(ossUtils.uploadUrl(CommonConstant.BUCKET_NAME, fileName, CommonConstant.PICTURE_EXPIRE_TIME));
        uploadUrlResponse.setDownloadUrl(ossUtils.downUrl(CommonConstant.BUCKET_NAME, fileName));
        return uploadUrlResponse;
    }
    
    @Override
    public Boolean updateAvatar(UpdateAvatarRequest updateAvatarRequest) {
        User user = this.getById(updateAvatarRequest.getUserId());
        if (user == null) {
            return false;
        }
        user.setAvatar(updateAvatarRequest.getUrl());
        return this.updateById(user);
    }
    
    public LoginAndRegisterResponse createJwt(LoginAndRegisterResponse loginAndRegisterResponse) {
        String userId = loginAndRegisterResponse.getUserId().toString();
        String accessToken = jwtUtil.generate(userId, CommonConstant.ACCESS_TOKEN_EXPIRE_TIME, CommonConstant.ACCESS_TOKEN_UNIT);
        String refreshToken = jwtUtil.generate(userId, CommonConstant.REFRESH_TOKEN_EXPIRE_TIME, CommonConstant.REFRESH_TOKEN_UNIT);
        
        loginAndRegisterResponse.setAccessToken(accessToken);
        loginAndRegisterResponse.setRefreshToken(refreshToken);
        
        stringRedisTemplate.opsForValue().set(CommonConstant.ACCESS_TOKEN_PREFIX + userId, accessToken, CommonConstant.ACCESS_TOKEN_EXPIRE_TIME, CommonConstant.ACCESS_TOKEN_UNIT);
        stringRedisTemplate.opsForValue().set(CommonConstant.REFRESH_TOKEN_PREFIX + userId, refreshToken, CommonConstant.REFRESH_TOKEN_EXPIRE_TIME, CommonConstant.REFRESH_TOKEN_UNIT);
        
        String nettyUri = serviceInstanceUtil.getServiceInstance(loginAndRegisterResponse.getUserId().toString());
        loginAndRegisterResponse.setNettyUri(nettyUri);
        
        // 获取并清除离线时间
        Long offlineTime = getAndClearOfflineTime(userId);
        loginAndRegisterResponse.setOfflineTime(offlineTime);
        
        return loginAndRegisterResponse;
    }
    
    public Long getAndClearOfflineTime(String userId) {
        String key = CommonConstant.OFFLINE_KEY_REDIS + userId;
        String value = stringRedisTemplate.opsForValue().get(key);
        
        
        
        if (StringUtils.isBlank(value)) {
            // 新用户或首次登录，没有离线记录
            log.debug("用户 {} 无离线记录", userId);
            return null;
        }
        
        Long offlineTime = Long.parseLong(value);
        log.info("用户 {} 上线，离线时间 {}", userId, offlineTime);
        return offlineTime;
    }
}
