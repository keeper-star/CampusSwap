package com.campusswap.service.impl;

import com.campusswap.entity.EmailVerification;
import com.campusswap.mapper.EmailVerificationMapper;
import com.campusswap.service.IEmailVerificationService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 邮箱验证码 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class EmailVerificationServiceImpl extends ServiceImpl<EmailVerificationMapper, EmailVerification> implements IEmailVerificationService {

}
