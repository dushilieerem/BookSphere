package com.booksphere.search.entity.es;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

import java.time.LocalDateTime;

/**
 * 涔︾睄鎼滅储鏂囨。 - 瀹借〃鎵佸钩鍖栬璁? * 灏嗕功绫嶅熀鏈俊鎭€佷綔鑰呬俊鎭€佸唴瀹圭畝浠嬫媿鎵佹垚涓€涓狣ocument
 */
@Data
@Document(indexName = "#{@elasticsearchConfig.getBookIndexName()}")
@Setting(settingPath = "/elasticsearch/book-settings.json")
public class BookDocument {
    
    @Id
    @Field(type = FieldType.Keyword)
    private Long id;
    
    /**
     * 涔﹀悕 - 楂樻潈閲嶅瓧娈?     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String title;
    
    /**
     * 浣滆€?- 涓瓑鏉冮噸瀛楁
     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String author;
    
    /**
     * 鍒嗙被
     */
    @Field(type = FieldType.Keyword)
    private String category;
    
    /**
     * 灏侀潰鍥綰RL锛堜笉鍏S锛屽彧瀛楿RL锛?     */
    @Field(type = FieldType.Keyword, index = false)
    private String coverUrl;
    
    /**
     * AI鐢熸垚鐨勬憳瑕?     */
    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String aiSummary;
    
    /**
     * 璇勫垎
     */
    @Field(type = FieldType.Double)
    private Double rating;
    
    /**
     * 璇勫垎浜烘暟
     */
    @Field(type = FieldType.Integer)
    private Integer ratingCount;
    
    /**
     * 闃呰娆℃暟
     */
    @Field(type = FieldType.Integer)
    private Integer readCount;
    
    /**
     * 鏀惰棌娆℃暟
     */
    @Field(type = FieldType.Integer)
    private Integer favoriteCount;
    
    /**
     * 鏍囩锛堟暟缁勶級
     */
    @Field(type = FieldType.Keyword)
    private String[] tags;
    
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
     * 鐘舵€侊細0-寰呰В鏋愶紝1-瑙ｆ瀽涓紝2-瑙ｆ瀽鎴愬姛锛?-瑙ｆ瀽澶辫触
     */
    @Field(type = FieldType.Integer)
    private Integer parseStatus;
    
    /**
     * 鏄惁鎺ㄨ崘
     */
    @Field(type = FieldType.Boolean)
    private Boolean recommended;
    
    /**
     * 浠锋牸锛堝崟浣嶏細鍒嗭級
     */
    @Field(type = FieldType.Integer)
    private Integer price;
    
    /**
     * 鍑虹増绀?     */
    @Field(type = FieldType.Keyword)
    private String publisher;
    
    /**
     * ISBN
     */
    @Field(type = FieldType.Keyword)
    private String isbn;
    
    /**
     * 鍑虹増鏃ユ湡
     */
    @Field(type = FieldType.Date, format = {}, pattern = "yyyy-MM-dd")
    private String publishDate;
    
    /**
     * 椤垫暟
     */
    @Field(type = FieldType.Integer)
    private Integer pageCount;
    
    /**
     * 璇█
     */
    @Field(type = FieldType.Keyword)
    private String language;
    
    /**
     * 鏂囦欢澶у皬锛堝瓧鑺傦級
     */
    @Field(type = FieldType.Long)
    private Long fileSize;
    
    /**
     * 鏂囦欢鏍煎紡
     */
    @Field(type = FieldType.Keyword)
    private String fileFormat;
    
    /**
     * 鎼滅储鏉冮噸锛堢敤浜庡姩鎬佽皟鏁达級
     */
    @Field(type = FieldType.Double)
    private Double searchWeight = 1.0;
}