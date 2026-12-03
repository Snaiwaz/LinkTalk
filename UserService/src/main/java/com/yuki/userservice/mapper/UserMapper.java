package com.yuki.userservice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yuki.userservice.model.entity.User;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {

}