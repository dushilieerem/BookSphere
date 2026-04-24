package com.booksphere.search.entity.es;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

import java.time.LocalDateTime;

/**
 * 涔﹁瘎鎼滅储鏂囨。
 */
@Data
@Document(indexName = "#{@elasticsearchConfig.getPostIndexName()}")
@Setting(settingPath = "/elasticsearch/post-settings.json")
public class PostDocument {
    
    @Id
    @Field(type = FieldType.Keyword)
    private Long id;
    
    /**
     * 鐢ㄦ埛ID
     */
    @Field(type = FieldType.Keyword)
    private Long userId;
    
    /**
     * 鐢ㄦ埛鍚?     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String username;
    
    /**
     * 鐢ㄦ埛鏄电О
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String nickname;
    
    /**
     * 鐢ㄦ埛澶村儚URL
     */
    @Field(type = FieldType.Keyword, index = false)
    private String avatarUrl;
    
    /**
     * 鍏宠仈涔︾睄ID
     */
    @Field(type = FieldType.Keyword)
    private Long bookId;
    
    /**
     * 鍏宠仈涔︾睄鏍囬
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String bookTitle;
    
    /**
     * 涔﹁瘎鍐呭 - 涓昏鎼滅储瀛楁
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String content;
    
    /**
     * AI妯℃嫙鐨勬枃椋?     */
    @Field(type = FieldType.Keyword)
    private String aiStyle;
    
    /**
     * 鐐硅禐鏁?     */
    @Field(type = FieldType.Integer)
    private Integer likeCount;
    
    /**
     * 璇勮鏁?     */
    @Field(type = FieldType.Integer)
    private Integer commentCount;
    
    /**
     * 鏀惰棌鏁?     */
    @Field(type = FieldType.Integer)
    private Integer favoriteCount;
    
    /**
     * 鏄惁涓篈I杈呭姪鍒涗綔
     */
    @Field(type = FieldType.Boolean)
    private Boolean aiAssisted;
    
    /**
     * 鍒涘缓鏃堕棿
     */
    @Field(type = FieldType.Date, format = {}, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    
    /**
     * 鏇存柊鏃堕棿
     */
    @Field(type = FieldType.Date, format = {}, pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    
    /**
     * 鐘舵€侊細0-姝ｅ父锛?-闅愯棌锛?-鍒犻櫎
     */
    @Field(type = FieldType.Integer)
    private Integer status;
    
    /**
     * 鏍囩锛堟暟缁勶級
     */
    @Field(type = FieldType.Keyword)
    private String[] tags;
    
    /**
     * 璇勫垎锛堝鏋滄槸瀵逛功绫嶇殑璇勫垎锛?     */
    @Field(type = FieldType.Double)
    private Double rating;
    
    /**
     * 鏄惁缃《
     */
    @Field(type = FieldType.Boolean)
    private Boolean pinned;
    
    /**
     * 鏄惁绮惧崕
     */
    @Field(type = FieldType.Boolean)
    private Boolean featured;
    
    /**
     * 闃呰娆℃暟
     */
    @Field(type = FieldType.Integer)
    private Integer readCount;
    
    /**
     * 鎼滅储鏉冮噸锛堢敤浜庡姩鎬佽皟鏁达級
     */
    @Field(type = FieldType.Double)
    private Double searchWeight = 1.0;
}