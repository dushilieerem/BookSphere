package com.booksphere.search.dto;

import lombok.Data;

import java.util.List;

/**
 * 鎼滅储璇锋眰鍙傛暟
 */
@Data
public class SearchRequest {
    
    /**
     * 鎼滅储鍏抽敭璇?     */
    private String keyword;
    
    /**
     * 鎼滅储绫诲瀷锛歛ll, book, post
     */
    private String type = "all";
    
    /**
     * 鍒嗙被绛涢€?     */
    private String category;
    
    /**
     * 鏍囩绛涢€?     */
    private List<String> tags;
    
    /**
     * 浣滆€呯瓫閫?     */
    private String author;
    
    /**
     * 鏈€浣庤瘎鍒?     */
    private Double minRating;
    
    /**
     * 鏈€楂樿瘎鍒?     */
    private Double maxRating;
    
    /**
     * 鏈€浣庝环鏍硷紙鍒嗭級
     */
    private Integer minPrice;
    
    /**
     * 鏈€楂樹环鏍硷紙鍒嗭級
     */
    private Integer maxPrice;
    
    /**
     * 鏄惁鍙樉绀烘帹鑽?     */
    private Boolean recommended;
    
    /**
     * 鏄惁鍙樉绀篈I杈呭姪鍒涗綔
     */
    private Boolean aiAssisted;
    
    /**
     * 鎺掑簭瀛楁锛歳elevance, rating, likeCount, createTime, updateTime
     */
    private String sortField = "relevance";
    
    /**
     * 鎺掑簭鏂瑰悜锛歛sc, desc
     */
    private String sortDirection = "desc";
    
    /**
     * 椤电爜锛堜粠0寮€濮嬶級
     */
    private Integer page = 0;
    
    /**
     * 姣忛〉澶у皬
     */
    private Integer size = 20;
    
    /**
     * 鏄惁鍚敤楂樹寒
     */
    private Boolean highlight = true;
    
    /**
     * 鏄惁鍚敤鑱氬悎鍒嗘瀽
     */
    private Boolean aggregation = false;
    
    /**
     * 鐢ㄦ埛ID锛堢敤浜庝釜鎬у寲鎼滅储锛?     */
    private Long userId;
    
    /**
     * 楠岃瘉璇锋眰鍙傛暟
     */
    public void validate() {
        if (page < 0) {
            page = 0;
        }
        if (size <= 0 || size > 100) {
            size = 20;
        }
        if (!"all".equals(type) && !"book".equals(type) && !"post".equals(type)) {
            type = "all";
        }
        if (!"asc".equals(sortDirection) && !"desc".equals(sortDirection)) {
            sortDirection = "desc";
        }
    }
}