package com.booksphere.search.mapper;

import com.booksphere.search.entity.es.BookDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 涔︾睄鏁版嵁璁块棶鎺ュ彛
 * 鐢ㄤ簬浠嶮ySQL鏌ヨ鏁版嵁骞惰浆鎹负ES鏂囨。
 */
@Mapper
public interface BookMapper {
    
    /**
     * 鏌ヨ鍗曚釜涔︾睄鏁版嵁锛堢敤浜嶦S鍚屾锛?     */
    @Select("""
        SELECT 
            b.id,
            b.title,
            b.author,
            b.category,
            b.cover AS coverUrl,
            b.ai_summary AS aiSummary,
            COALESCE((
                SELECT AVG(rating) 
                FROM t_rating 
                WHERE book_id = b.id AND is_deleted = 0
            ), 0.0) AS rating,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_rating 
                WHERE book_id = b.id AND is_deleted = 0
            ), 0) AS ratingCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = b.id AND type = 3 AND is_deleted = 0
            ), 0) AS readCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = b.id AND type = 2 AND is_deleted = 0
            ), 0) AS favoriteCount,
            (
                SELECT GROUP_CONCAT(DISTINCT tag)
                FROM t_book_tag 
                WHERE book_id = b.id AND is_deleted = 0
            ) AS tags,
            b.create_time AS createTime,
            b.update_time AS updateTime,
            b.parse_status AS parseStatus,
            CASE 
                WHEN b.recommended = 1 THEN true 
                ELSE false 
            END AS recommended,
            COALESCE(b.price, 0) AS price,
            b.publisher,
            b.isbn,
            DATE_FORMAT(b.publish_date, '%Y-%m-%d') AS publishDate,
            b.page_count AS pageCount,
            b.language,
            b.file_size AS fileSize,
            b.file_format AS fileFormat,
            1.0 AS searchWeight
        FROM t_book b
        WHERE b.id = #{bookId} 
          AND b.is_deleted = 0
    """)
    BookDocument selectBookForEs(@Param("bookId") Long bookId);
    
    /**
     * 鍒嗛〉鏌ヨ涔︾睄鏁版嵁锛堢敤浜庡叏閲忓悓姝ワ級
     */
    @Select("""
        <script>
        SELECT 
            b.id,
            b.title,
            b.author,
            b.category,
            b.cover AS coverUrl,
            b.ai_summary AS aiSummary,
            COALESCE((
                SELECT AVG(rating) 
                FROM t_rating 
                WHERE book_id = b.id AND is_deleted = 0
            ), 0.0) AS rating,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_rating 
                WHERE book_id = b.id AND is_deleted = 0
            ), 0) AS ratingCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = b.id AND type = 3 AND is_deleted = 0
            ), 0) AS readCount,
            COALESCE((
                SELECT COUNT(*) 
                FROM t_interaction 
                WHERE target_id = b.id AND type = 2 AND is_deleted = 0
            ), 0) AS favoriteCount,
            (
                SELECT GROUP_CONCAT(DISTINCT tag)
                FROM t_book_tag 
                WHERE book_id = b.id AND is_deleted = 0
            ) AS tags,
            b.create_time AS createTime,
            b.update_time AS updateTime,
            b.parse_status AS parseStatus,
            CASE 
                WHEN b.recommended = 1 THEN true 
                ELSE false 
            END AS recommended,
            COALESCE(b.price, 0) AS price,
            b.publisher,
            b.isbn,
            DATE_FORMAT(b.publish_date, '%Y-%m-%d') AS publishDate,
            b.page_count AS pageCount,
            b.language,
            b.file_size AS fileSize,
            b.file_format AS fileFormat,
            1.0 AS searchWeight
        FROM t_book b
        WHERE b.is_deleted = 0
        ORDER BY b.id
        LIMIT #{offset}, #{limit}
        </script>
    """)
    List<BookDocument> selectBooksForEs(@Param("offset") int offset, @Param("limit") int limit);
    
    /**
     * 鏌ヨ闇€瑕佸悓姝ョ殑涔︾睄ID鍒楄〃
     */
    @Select("""
        SELECT id 
        FROM t_book 
        WHERE is_deleted = 0 
          AND (update_time > #{lastSyncTime} OR create_time > #{lastSyncTime})
        ORDER BY id
    """)
    List<Long> selectBooksNeedSync(@Param("lastSyncTime") String lastSyncTime);
    
    /**
     * 缁熻涔︾睄鎬绘暟
     */
    @Select("SELECT COUNT(*) FROM t_book WHERE is_deleted = 0")
    int countBooks();
}