package com.booksphere.search.mapper;

import com.booksphere.search.entity.es.PostDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 涔﹁瘎鏁版嵁璁块棶鎺ュ彛
 * 鐢ㄤ簬浠嶮ySQL鏌ヨ鏁版嵁骞惰浆鎹负ES鏂囨。
 */
@Mapper
public interface PostMapper {
    
    /**
     * 鏌ヨ鍗曚釜涔﹁瘎鏁版嵁锛堢敤浜嶦S鍚屾锛?     */
    @Select("""
        SELECT 
            p.id,
            p.user_id AS userId,
            u.username,
            u.nickname,
            u.avatar AS avatarUrl,
            p.book_id AS bookId,
            b.title AS bookTitle,
            p.content,
            p.ai_style AS aiStyle,
            p.like_count AS likeCount,
            p.comment_count AS commentCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = p.id AND type = 2 AND is_deleted = 0
            ), 0) AS favoriteCount,
            CASE 
                WHEN p.is_ai_assisted = 1 THEN true 
                ELSE false 
            END AS aiAssisted,
            p.create_time AS createTime,
            p.update_time AS updateTime,
            p.status,
            (
                SELECT GROUP_CONCAT(DISTINCT tag)
                FROM t_post_tag 
                WHERE post_id = p.id AND is_deleted = 0
            ) AS tags,
            COALESCE((
                SELECT rating 
                FROM t_rating 
                WHERE book_id = p.book_id AND user_id = p.user_id AND is_deleted = 0
                LIMIT 1
            ), 0.0) AS rating,
            CASE 
                WHEN p.pinned = 1 THEN true 
                ELSE false 
            END AS pinned,
            CASE 
                WHEN p.featured = 1 THEN true 
                ELSE false 
            END AS featured,
            COALESCE(p.read_count, 0) AS readCount,
            1.0 AS searchWeight
        FROM t_post p
        LEFT JOIN t_user u ON p.user_id = u.id AND u.is_deleted = 0
        LEFT JOIN t_book b ON p.book_id = b.id AND b.is_deleted = 0
        WHERE p.id = #{postId} 
          AND p.is_deleted = 0
    """)
    PostDocument selectPostForEs(@Param("postId") Long postId);
    
    /**
     * 鍒嗛〉鏌ヨ涔﹁瘎鏁版嵁锛堢敤浜庡叏閲忓悓姝ワ級
     */
    @Select("""
        <script>
        SELECT 
            p.id,
            p.user_id AS userId,
            u.username,
            u.nickname,
            u.avatar AS avatarUrl,
            p.book_id AS bookId,
            b.title AS bookTitle,
            p.content,
            p.ai_style AS aiStyle,
            p.like_count AS likeCount,
            p.comment_count AS commentCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = p.id AND type = 2 AND is_deleted = 0
            ), 0) AS favoriteCount,
            CASE 
                WHEN p.is_ai_assisted = 1 THEN true 
                ELSE false 
            END AS aiAssisted,
            p.create_time AS createTime,
            p.update_time AS updateTime,
            p.status,
            (
                SELECT GROUP_CONCAT(DISTINCT tag)
                FROM t_post_tag 
                WHERE post_id = p.id AND is_deleted = 0
            ) AS tags,
            COALESCE((
                SELECT rating 
                FROM t_rating 
                WHERE book_id = p.book_id AND user_id = p.user_id AND is_deleted = 0
                LIMIT 1
            ), 0.0) AS rating,
            CASE 
                WHEN p.pinned = 1 THEN true 
                ELSE false 
            END AS pinned,
            CASE 
                WHEN p.featured = 1 THEN true 
                ELSE false 
            END AS featured,
            COALESCE(p.read_count, 0) AS readCount,
            1.0 AS searchWeight
        FROM t_post p
        LEFT JOIN t_user u ON p.user_id = u.id AND u.is_deleted = 0
        LEFT JOIN t_book b ON p.book_id = b.id AND b.is_deleted = 0
        WHERE p.is_deleted = 0
        ORDER BY p.id
        LIMIT #{offset}, #{limit}
        </script>
    """)
    List<PostDocument> selectPostsForEs(@Param("offset") int offset, @Param("limit") int limit);
    
    /**
     * 鏌ヨ闇€瑕佸悓姝ョ殑涔﹁瘎ID鍒楄〃
     */
    @Select("""
        SELECT id 
        FROM t_post 
        WHERE is_deleted = 0 
          AND (update_time > #{lastSyncTime} OR create_time > #{lastSyncTime})
        ORDER BY id
    """)
    List<Long> selectPostsNeedSync(@Param("lastSyncTime") String lastSyncTime);
    
    /**
     * 缁熻涔﹁瘎鎬绘暟
     */
    @Select("SELECT COUNT(*) FROM t_post WHERE is_deleted = 0")
    int countPosts();
}