package com.yuki.userservice.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yuki.common.common.BaseResponse;
import com.yuki.common.common.ErrorCode;
import com.yuki.common.common.ResultUtils;
import com.yuki.common.exception.BusinessException;
import com.yuki.userservice.model.dto.FriendDTO;
import com.yuki.userservice.model.dto.PageResponse;
import com.yuki.userservice.model.vo.FriendDetailVO;
import com.yuki.userservice.service.FriendService;
import lombok.extern.slf4j.Slf4j;
import com.yuki.userservice.model.dto.request.PageRequest;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/contact")
public class ContactController {
    
    private final FriendService friendService;
    
//    private final ApplyFriendService applyFriendService;
    
    public ContactController(FriendService friendService) {
        this.friendService = friendService;
    }
    
    /**
     * 搜索用户（手机号或邮箱）
     *
     * @param userId 用户ID
     * @param keyword 搜索关键字（手机号或邮箱）
     * @return 用户详情
     */
    
    @GetMapping("/{userId}/user/search")
    public BaseResponse<?> searchUser(@PathVariable String userId, @RequestParam(value = "keyword") String keyword) {
        try {
            FriendDetailVO friendDetail = friendService.searchUserByKeyword(userId, keyword);
            return ResultUtils.success(friendDetail);
        } catch (BusinessException e) {
            log.error("用户 {} 搜索失败，关键字 {}，原因：{}", userId, keyword, e.getMessage());
            return ResultUtils.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("用户 {} 搜索失败，关键字 {}，原因：{}", userId, keyword, e.getMessage());
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR);
        }
    }
    
    /**
     * 获取联系人列表
     *
     * @param userId      用户ID
     * @param pageRequest 分页参数
     * @param key         查询关键字
     * @return 联系人列表（分页）
     */
    @GetMapping("/{userId}/friend")
    public BaseResponse<?> getFriends(
            @PathVariable String userId,
            PageRequest pageRequest,
            @RequestParam(value = "key", defaultValue = "") String key) {
        try {
            // 查询分页数据
            IPage<FriendDTO> friendsPage = friendService.getFriends(userId, pageRequest, key);
            
            // 使用 PageResponse 统一返回格式
            return ResultUtils.success(PageResponse.of(friendsPage));
            
        } catch (BusinessException e) {
            log.error("获取好友列表失败，用户ID：{}，原因：{}", userId, e.getMessage());
            return ResultUtils.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("获取好友列表失败，用户ID：{}，原因：{}", userId, e.getMessage());
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR);
        }
    }
    
    /**
     * 发送好友申请
     *
     * @param userId        发送者用户ID
     * @param receiveuserId 接收者用户ID
     * @param request         申请信息
     * @return 是否成功
     */
//    @PostMapping("/{userId}/friend/{receiveuserId}")
//    public BaseResponse<?> sendFriendRequest(
//            @PathVariable("userId") String userId,
//            @PathVariable("receiveuserId") String receiveuserId,
//            @Valid @RequestBody AddFriendRequest request) {
//        try {
//            Long senderId = Long.valueOf(userId);
//            Long receiverId = Long.valueOf(receiveuserId);
//            Long applyFriendId = applyFriendService.sendFriendRequest(senderId, receiverId, request.getMsg());
//            return ResultUtils.success(applyFriendId != null);
//        } catch (NumberFormatException e) {
//            log.error("发送好友申请失败，用户ID格式错误，发送者：{}，接收者：{}", userId, receiveuserId);
//            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "用户ID格式错误");
//        } catch (BusinessException e) {
//            log.error("发送好友申请失败，发送者：{}，接收者：{}，原因：{}", userId, receiveuserId, e.getMessage());
//            return ResultUtils.error(e.getCode(), e.getMessage());
//        } catch (Exception e) {
//            log.error("发送好友申请失败，发送者：{}，接收者：{}，原因：{}", userId, receiveuserId, e.getMessage(), e);
//            return ResultUtils.error(ErrorCode.SYSTEM_ERROR);
//        }
//    }
}
