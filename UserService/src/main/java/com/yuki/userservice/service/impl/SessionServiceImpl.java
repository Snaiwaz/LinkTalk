package com.yuki.userservice.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import com.yuki.userservice.mapper.SessionMapper;
import com.yuki.userservice.model.entity.Session;
import com.yuki.userservice.service.SessionService;
import org.springframework.stereotype.Service;


@Service
public class SessionServiceImpl extends ServiceImpl<SessionMapper, Session>
    implements SessionService {

}