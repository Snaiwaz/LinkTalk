package com.yuki.userservice.model.dto.request;


import lombok.Data;

@Data
public class UpdateAvatarRequest {

    private String url;

    private Long userId;
}