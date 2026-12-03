package com.yuki.offlinedataservice.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import com.yuki.common.common.ErrorCode;
import com.yuki.common.constant.CommonConstant;
import com.yuki.common.exception.ThrowUtils;
import com.yuki.common.model.dto.MessageBody;
import com.yuki.common.model.dto.MessageRequest;
import com.yuki.common.model.vo.MessageResponse;
import com.yuki.offlinedataservice.client.UserServiceClient;
import com.yuki.offlinedataservice.mapper.MessageMapper;
import com.yuki.offlinedataservice.model.dto.HistoryMessageRequest;
import com.yuki.offlinedataservice.model.dto.OfflineMessageRequest;
import com.yuki.offlinedataservice.model.entity.Message;
import com.yuki.offlinedataservice.service.MessageService;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;


@Service
@Slf4j
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements MessageService{
    
    @Override
    public void saveMessageToMySQL(MessageRequest messageRequest) {
        Message message = new Message();
        BeanUtil.copyProperties(messageRequest, message);
        message.setContent(messageRequest.getBody().getContent());
        message.setReplyId(messageRequest.getBody().getReplyId());
        ThrowUtils.throwIf(!this.save(message), ErrorCode.SYSTEM_ERROR);
    }
    
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    
    @Resource
    private MessageMapper messageMapper;
    
    @Resource
    private UserServiceClient userServiceClient;
    
    // ======================= 离线消息查询 ========================
    @Override
    public Map<Long, List<MessageResponse>> getOfflineMessages(OfflineMessageRequest offlineMessageRequest) {
        Long userId = offlineMessageRequest.getUserId();
        Long offlineTime = offlineMessageRequest.getOfflineTime();
        
        if (userId == null || offlineTime == null) {
            return Collections.emptyMap();
        }
        
        // 获取用户的所有会话
        List<Long> sessionIds = userServiceClient.getSessionIdsByUserId(userId);
        if (sessionIds == null || sessionIds.isEmpty()) {
            return Collections.emptyMap();
        }
        
        // 遍历每个会话，获取离线后的消息
        Map<Long, List<MessageResponse>> result = new HashMap<>();
        long hotBoundary = System.currentTimeMillis() - CommonConstant.SEVEN_DAYS_MILLIS;
        
        for (Long sessionId : sessionIds) {
            List<MessageResponse> message = getMessagesAfter(sessionId, offlineTime, hotBoundary);
            if (!message.isEmpty()) {
                result.put(sessionId, message);
            }
        }
        
        log.info("用户 {} 离线消息查询完成，共 {} 个会话有新消息", userId, result.size());
        return result;
    }
    
    /**
     * 获取指定时间之后的消息（离线消息）
     */
    private List<MessageResponse> getMessagesAfter(Long sessionId, long afterTime, long hotBoundary) {
        List<MessageResponse> result = new ArrayList<>();
        
        // 查 Redis（热数据）
        if (afterTime >= hotBoundary) {
            // 离线时间在热数据范围内，直接查Redis
            List<MessageResponse> redisMessages = getMessagesFromRedisAfter(sessionId, afterTime);
            result.addAll(redisMessages);
        } else {
            // 离线时间在冷数据范围，需要同时查 Redis 和 MySQL
            // 先查 Redis 所有的热数据
            List<MessageResponse> redisMessages = getMessagesFromRedisAfter(sessionId, hotBoundary);
            result.addAll(redisMessages);
            
            // 再查 MySQL 冷数据
            List<MessageResponse> mysqlMessages = getMessagesFromMySQLAfter(sessionId, afterTime, hotBoundary);
            result.addAll(mysqlMessages);
        }
        
        // 按时间正序（旧消息在前）
        result.sort(Comparator.comparing(MessageResponse::getCreatedTime));
        return result;
    }
    
    /**
     * 从 Redis 获取指定时间之后的消息
     */
    private List<MessageResponse> getMessagesFromRedisAfter(Long sessionId, long afterTime) {
        String key = CommonConstant.SESSION_KEY_REDIS + sessionId;
        // (afterTime, +inf] 开区间，不包含 afterTime 这一刻的消息
        Set<String> messageJsonSet = stringRedisTemplate.opsForZSet()
                .rangeByScore(key, afterTime+1, Double.MAX_VALUE);
        
        if (messageJsonSet == null || messageJsonSet.isEmpty()) {
            return Collections.emptyList();
        }
        
        List<MessageResponse> messages = new ArrayList<>();
        for (String json : messageJsonSet) {
            messages.add(JSON.parseObject(json, MessageResponse.class));
        }
        return messages;
    }
    
    /**
     * 从 MySQL 获取冷数据区间的离线消息
     */
    private List<MessageResponse> getMessagesFromMySQLAfter(Long sessionId, long afterTime, long beforeTime) {
        QueryWrapper<Message> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("session_id", sessionId)
                .gt("created_time", new Date(afterTime))
                .lt("created_time", new Date(beforeTime))
                .orderByAsc("created_time");
        
        List<Message> messages = messageMapper.selectList(queryWrapper);
        return convertToResponses(messages);
    }
    
    // ==================== 历史消息查询（往上翻页） ====================
    
    @Override
    public List<MessageResponse> getHistoryMessages(HistoryMessageRequest request) {
        Long sessionId = request.getSessionId();
        Long beforeTime = request.getBeforeTime();
        int limit = request.getLimit() != null ? request.getLimit() : CommonConstant.DEFAULT_LIMIT;
        
        if (sessionId == null || beforeTime == null) {
            return Collections.emptyList();
        }
        
        long hotBoundary = System.currentTimeMillis() - CommonConstant.SEVEN_DAYS_MILLIS;
        
        List<MessageResponse> result = new ArrayList<>();
        
        // 如果 beforeTime 在热数据范围内，先查Redis
        if (beforeTime > hotBoundary) {
            List<MessageResponse> redisMessages = getMessagesFromRedisBefore(sessionId, beforeTime, limit);
            result.addAll(redisMessages);
        }
        
        // 2. Redis 不够，再查 MySQL
        if (result.size() < limit) {
            int remaining = limit - result.size();
            // MySQL 查询的 beforeTime：取 Redis 最早消息的时间，或者原始 beforeTime
            long mysqlBeforeTime = beforeTime > hotBoundary ? hotBoundary : beforeTime;
            
            List<MessageResponse> mysqlMessages = getMessagesFromMySQLBefore(sessionId, mysqlBeforeTime, remaining);
            result.addAll(mysqlMessages);
        }
        
        // 按时间倒序（新消息在前，符合往上翻页的习惯）
        result.sort(Comparator.comparing(MessageResponse::getCreatedTime).reversed());
        return result;
    }
    
    /**
     * 从 Redis 获取指定时间之前的消息
     */
    private List<MessageResponse> getMessagesFromRedisBefore(Long sessionId, long beforeTime, int limit) {
        String key = CommonConstant.SESSION_KEY_REDIS + sessionId;
        // [0, beforeTime) 左闭右开
        Set<String> messageJsonSet = stringRedisTemplate.opsForZSet()
                .reverseRangeByScore(key, 0, beforeTime - 1, 0, limit);
        
        if (messageJsonSet == null || messageJsonSet.isEmpty()) {
            return Collections.emptyList();
        }
        
        List<MessageResponse> messages = new ArrayList<>();
        for (String json : messageJsonSet) {
            messages.add(JSON.parseObject(json, MessageResponse.class));
        }
        return messages;
    }
    
    /**
     * 从 MySQL 获取指定时间之前的消息
     */
    private List<MessageResponse> getMessagesFromMySQLBefore(Long sessionId, long beforeTime, int limit) {
        QueryWrapper<Message> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("session_id", sessionId)
                .lt("created_time", new Date(beforeTime))
                .orderByDesc("created_time")
                .last("LIMIT " + limit);
        
        List<Message> messages = messageMapper.selectList(queryWrapper);
        return convertToResponses(messages);
    }
    
    // ================================ 数据转换 ====================================
    private List<MessageResponse> convertToResponses(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        
        List<MessageResponse> responses = new ArrayList<>();
        for (Message message : messages) {
            MessageResponse response = new MessageResponse();
            response.setMessageId(message.getMessageId());
            response.setSessionId(message.getSessionId());
            response.setSenderId(message.getSenderId());
            response.setType(message.getType());
            response.setSessionType(message.getSessionType());
            // MySQL 的 Date 转时间戳字符串，保持和 Redis 数据格式一致
            response.setCreatedTime(String.valueOf(message.getCreatedTime()));
            
            MessageBody body = new MessageBody();
            body.setContent(message.getContent());
            body.setReplyId(message.getReplyId());
            response.setBody(body);
            
            responses.add(response);
        }
        return responses;
    }
}