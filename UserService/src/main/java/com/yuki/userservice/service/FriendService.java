package com.yuki.userservice.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.yuki.userservice.model.dto.FriendDTO;
import com.yuki.userservice.model.entity.Friend;
import com.yuki.userservice.model.vo.FriendDetailVO;
import com.yuki.userservice.model.dto.request.PageRequest;

/**
 * 好友功能接口
 *
 * 功能说明：
 * - 管理好友关系的完整生命周期
 * - 支持添加、删除、拉黑好友等操作
 * - 提供好友列表查询和详情查询功能
 */
public interface FriendService extends IService<Friend> {
    
    /**
     * 根据关键字搜索用户（手机号或邮箱）
     *
     * @param userId 当前用户ID
     * @param keyword 搜索关键字（手机号或邮箱）
     * @return FriendDetailVO 对象
     */
    FriendDetailVO searchUserByKeyword(String userId, String keyword);
    
    /**
     * 获取好友的详细信息
     *
     * @param userId   当前用户Id
     * @param friendId 好友Id
     * @return FriendDetailVO 对象
     */
    FriendDetailVO getFriendDetails(String userId, String friendId);
    
    /**
     * 获取用户的好友列表
     *
     * 支持分页和关键字搜索
     *
     * @param userId      用户ID
     * @param pageRequest 分页参数
     * @param key         搜索关键字
     * @return 分页的好友DTO列表
     */
    IPage<FriendDTO> getFriends(String userId, PageRequest pageRequest, String key);
}
