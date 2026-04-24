package com.booksphere.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.booksphere.common.util.JwtUtils;
import com.booksphere.entity.User;
import com.booksphere.user.dto.UserLoginDTO;
import com.booksphere.user.dto.UserRegisterDTO;
import com.booksphere.user.mapper.UserMapper;
import com.booksphere.user.service.UserService;
import com.booksphere.user.vo.UserLoginVO;
import com.booksphere.user.vo.UserProfileVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * 用户服务实现
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    // ========== 注册 ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserLoginVO register(UserRegisterDTO dto) {
        log.info("📝 用户注册请求 - phone: {}, username: {}", dto.getPhone(), dto.getUsername());

        // 1. 并发防重：检查手机号是否已注册
        Long phoneCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getPhone, dto.getPhone()));
        if (phoneCount > 0) {
            throw new RuntimeException("该手机号已注册");
        }

        // 2. 并发防重：检查用户名是否已存在
        Long usernameCount = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername()));
        if (usernameCount > 0) {
            throw new RuntimeException("该用户名已被占用");
        }

        // 3. 密码脱敏：BCrypt 加密
        String encodedPassword = passwordEncoder.encode(dto.getPassword());

        // 4. 构建用户实体
        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPhone(dto.getPhone());
        user.setPassword(encodedPassword);
        // 默认昵称：书友_随机后缀
        user.setNickname("书友_" + UUID.randomUUID().toString().substring(0, 6));
        // 默认头像（可替换为 MinIO 默认头像地址）
        user.setAvatar("https://booksphere-minio.example.com/default-avatar.png");
        user.setStatus(0);       // 正常状态
        user.setIsDeleted(0);    // 未删除

        // 5. 落盘
        userMapper.insert(user);

        log.info("✅ 用户注册成功 - userId: {}, username: {}", user.getId(), user.getUsername());

        // 6. 注册即登录，签发 Token
        String token = JwtUtils.createToken(user.getId(), user.getUsername(), jwtSecret, jwtExpiration);

        return UserLoginVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .token(token)
                .tokenExpireIn(jwtExpiration)
                .build();
    }

    // ========== 登录 ==========

    @Override
    public UserLoginVO login(UserLoginDTO dto) {
        log.info("🔑 用户登录请求 - account: {}", dto.getAccount());

        // 1. 根据手机号或用户名查询用户
  User user = userMapper.selectOne(
            new LambdaQueryWrapper<User>()
                    .select(User.class, info -> !info.getColumn().equals("password") || true) // 强制选中所有字段包括password
                    // 或者更简单地直接指定要查的字段列表（包含password）
                    .select(User::getId, User::getUsername, User::getPassword, User::getPhone, User::getNickname, User::getAvatar, User::getStatus)
                    .and(wrapper -> wrapper.eq(User::getPhone, dto.getAccount())
                                           .or()
                                           .eq(User::getUsername, dto.getAccount()))
    );

        if (user == null) {
            log.warn("⚠️ 登录失败：账号 {} 不存在", dto.getAccount());
            throw new RuntimeException("账号或密码错误");
        }

        // 2. 检查账号状态
        if (user.getStatus() != null && user.getStatus() == 1) {
            throw new RuntimeException("该账号已被封禁");
        }

        // 3. 安全比对密码（必须用 checkpw，不能用加密后对比）
        if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            log.warn("❌ 登录失败：密码校验未通过。用户ID: {}, 库中密码头: {}", 
                 user.getId(), user.getPassword().substring(0, Math.min(5, user.getPassword().length())));
            throw new RuntimeException("账号或密码错误");
        }

        log.info("✅ 用户登录成功 - userId: {}", user.getId());

        // 4. 签发 Token
        String token = JwtUtils.createToken(user.getId(), user.getUsername(), jwtSecret, jwtExpiration);

        return UserLoginVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .token(token)
                .tokenExpireIn(jwtExpiration)
                .build();
    }

    // ========== 获取个人信息 ==========

    @Override
    public UserProfileVO getProfile(Long userId) {
        log.info("👤 获取用户信息 - userId: {}", userId);

        // 1. 查询用户
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // 2. 转换为 VO（剔除敏感字段）
        UserProfileVO vo = new UserProfileVO();
        BeanUtils.copyProperties(user, vo);

        return vo;
    }
}
