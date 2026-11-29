package com.campusswap.dto;

import lombok.Data;

@Data
public class UpdateUserDTO {
    private String nickname;
    private String avatar;
    private String bio;
    private String campus;
}
