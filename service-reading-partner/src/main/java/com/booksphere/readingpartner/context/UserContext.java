package com.booksphere.readingpartner.context;

/**
 * 用户上下文管理
 * 用于全链路隐式传递用户信息，防止越权访问
 */
public class UserContext {
    
    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<Long> BOOK_ID = new ThreadLocal<>();
    private static final ThreadLocal<Integer> CURRENT_PAGE = new ThreadLocal<>();
    
    /**
     * 设置用户ID
     */
    public static void setUserId(Long userId) {
        USER_ID.set(userId);
    }
    
    /**
     * 获取用户ID
     */
    public static Long getUserId() {
        return USER_ID.get();
    }
    
    /**
     * 设置书籍ID
     */
    public static void setBookId(Long bookId) {
        BOOK_ID.set(bookId);
    }
    
    /**
     * 获取书籍ID
     */
    public static Long getBookId() {
        return BOOK_ID.get();
    }
    
    /**
     * 设置当前阅读页码
     */
    public static void setCurrentPage(Integer page) {
        CURRENT_PAGE.set(page);
    }
    
    /**
     * 获取当前阅读页码
     */
    public static Integer getCurrentPage() {
        return CURRENT_PAGE.get();
    }
    
    /**
     * 检查是否已设置用户ID
     */
    public static boolean hasUserId() {
        return USER_ID.get() != null;
    }
    
    /**
     * 检查是否已设置书籍ID
     */
    public static boolean hasBookId() {
        return BOOK_ID.get() != null;
    }
    
    /**
     * 检查是否已设置当前页码
     */
    public static boolean hasCurrentPage() {
        return CURRENT_PAGE.get() != null;
    }
    
    /**
     * 获取用户ID，如果未设置则抛出异常
     */
    public static Long requireUserId() {
        Long userId = USER_ID.get();
        if (userId == null) {
            throw new IllegalStateException("用户ID未设置");
        }
        return userId;
    }
    
    /**
     * 获取书籍ID，如果未设置则抛出异常
     */
    public static Long requireBookId() {
        Long bookId = BOOK_ID.get();
        if (bookId == null) {
            throw new IllegalStateException("书籍ID未设置");
        }
        return bookId;
    }
    
    /**
     * 获取当前页码，如果未设置则抛出异常
     */
    public static Integer requireCurrentPage() {
        Integer page = CURRENT_PAGE.get();
        if (page == null) {
            throw new IllegalStateException("当前页码未设置");
        }
        return page;
    }
    
    /**
     * 清理上下文
     */
    public static void clear() {
        USER_ID.remove();
        BOOK_ID.remove();
        CURRENT_PAGE.remove();
    }
    
    /**
     * 获取上下文快照
     */
    public static ContextSnapshot getSnapshot() {
        return new ContextSnapshot(
                USER_ID.get(),
                BOOK_ID.get(),
                CURRENT_PAGE.get()
        );
    }
    
    /**
     * 上下文快照类
     */
    public static class ContextSnapshot {
        private final Long userId;
        private final Long bookId;
        private final Integer currentPage;
        
        public ContextSnapshot(Long userId, Long bookId, Integer currentPage) {
            this.userId = userId;
            this.bookId = bookId;
            this.currentPage = currentPage;
        }
        
        public Long getUserId() { return userId; }
        public Long getBookId() { return bookId; }
        public Integer getCurrentPage() { return currentPage; }
        
        @Override
        public String toString() {
            return String.format("ContextSnapshot{userId=%s, bookId=%s, currentPage=%s}", 
                    userId, bookId, currentPage);
        }
    }
}