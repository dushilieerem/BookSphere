package com.booksphere.common.util;

/**
 * 用户上下文工具（ThreadLocal 实现）
 *
 * 在网关层通过过滤器从 Header 提取 X-User-Id 后存入 ThreadLocal，
 * 业务代码中直接调用 UserContext.getUserId() 获取当前登录用户 ID。
 *
 * 使用示例：
 *   // 在拦截器或过滤器中
 *   UserContext.setUserId(userId);
 *
 *   // 在业务代码中
 *   Long currentUserId = UserContext.getUserId();
 */
public class UserContext {

    private static final ThreadLocal<Long> USER_ID_HOLDER = new ThreadLocal<>();

    /**
     * 设置当前用户 ID
     */
    public static void setUserId(Long userId) {
        USER_ID_HOLDER.set(userId);
    }

    /**
     * 获取当前用户 ID
     */
    public static Long getUserId() {
        return USER_ID_HOLDER.get();
    }

    /**
     * 清除当前用户 ID（防止内存泄漏）
     */
    public static void clear() {
        USER_ID_HOLDER.remove();
    }
}
