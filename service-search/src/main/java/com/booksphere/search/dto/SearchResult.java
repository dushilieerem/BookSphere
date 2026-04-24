package com.booksphere.search.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 鎼滅储缁撴灉
 */
@Data
public class SearchResult<T> {
    
    /**
     * 鎬昏褰曟暟
     */
    private Long total;
    
    /**
     * 褰撳墠椤电爜
     */
    private Integer page;
    
    /**
     * 姣忛〉澶у皬
     */
    private Integer size;
    
    /**
     * 鎬婚〉鏁?     */
    private Integer totalPages;
    
    /**
     * 鏁版嵁鍒楄〃
     */
    private List<T> data;
    
    /**
     * 楂樹寒淇℃伅
     */
    private Map<String, List<String>> highlights;
    
    /**
     * 鑱氬悎鍒嗘瀽缁撴灉
     */
    private Map<String, Object> aggregations;
    
    /**
     * 鎼滅储鑰楁椂锛堟绉掞級
     */
    private Long took;
    
    /**
     * 鏄惁鍛戒腑缂撳瓨
     */
    private Boolean cached = false;
    
    /**
     * 鏄惁闄嶇骇鍒癕ySQL鏌ヨ
     */
    private Boolean fallback = false;
    
    /**
     * 閿欒淇℃伅
     */
    private String error;
    
    /**
     * 鍒涘缓鎴愬姛鐨勬悳绱㈢粨鏋?     */
    public static <T> SearchResult<T> success(List<T> data, Long total, Integer page, Integer size, Long took) {
        SearchResult<T> result = new SearchResult<>();
        result.setData(data);
        result.setTotal(total);
        result.setPage(page);
        result.setSize(size);
        result.setTook(took);
        result.setTotalPages((int) Math.ceil((double) total / size));
        return result;
    }
    
    /**
     * 鍒涘缓澶辫触鐨勬悳绱㈢粨鏋?     */
    public static <T> SearchResult<T> error(String error) {
        SearchResult<T> result = new SearchResult<>();
        result.setError(error);
        result.setTotal(0L);
        result.setPage(0);
        result.setSize(20);
        result.setTotalPages(0);
        return result;
    }
}