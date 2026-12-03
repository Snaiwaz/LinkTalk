package com.yuki.offlinedataservice.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.yuki.common.model.dto.MessageRequest;
import com.yuki.common.model.vo.MessageResponse;
import com.yuki.offlinedataservice.model.dto.HistoryMessageRequest;
import com.yuki.offlinedataservice.model.dto.OfflineMessageRequest;
import com.yuki.offlinedataservice.model.entity.Message;

import java.util.List;
import java.util.Map;


public interface MessageService extends IService<Message> {
    
    void saveMessageToMySQL(MessageRequest messageRequest);
    
    /**
     * 获取离线消息
     *
     * @return Map<sessionId, 消息列表>
     */
    Map<Long, List<MessageResponse>> getOfflineMessages(OfflineMessageRequest request);
    
    /**
     * 获取历史消息（冷热融合查询）
     */
    List<MessageResponse> getHistoryMessages(HistoryMessageRequest request);

}
