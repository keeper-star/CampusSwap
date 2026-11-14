package com.campusswap.DTO;

import lombok.Data;

@Data
public class UpdateUserDTO {
    private String nickname;
    private String avatar;
    private String bio;
    private String campus;
}
