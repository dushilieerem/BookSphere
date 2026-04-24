package com.booksphere.search.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Canal Binlog 娑堟伅瀹炰綋
 */
@Data
public class CanalMessage {
    
    /**
     * 鏁版嵁搴撳悕
     */
    private String database;
    
    /**
     * 琛ㄥ悕
     */
    private String table;
    
    /**
     * 鎿嶄綔绫诲瀷锛欼NSERT, UPDATE, DELETE
     */
    private String type;
    
    /**
     * 鎿嶄綔鏃堕棿鎴?     */
    private Long es;
    
    /**
     * 浜嬪姟寮€濮嬫椂闂?     */
    private Long ts;
    
    /**
     * SQL璇彞
     */
    private String sql;
    
    /**
     * 涓婚敭鍚嶇О鍒楄〃
     */
    private List<String> pkNames;
    
    /**
     * 鍙樻洿鍓嶇殑鏁版嵁锛圲PDATE鍜孌ELETE鏃舵湁鍊硷級
     */
    private List<Map<String, Object>> old;
    
    /**
     * 鍙樻洿鍚庣殑鏁版嵁
     */
    private List<Map<String, Object>> data;
    
    /**
     * 鏄惁DDL璇彞
     */
    private Boolean isDdl;
    
    /**
     * 鑾峰彇涓婚敭鍊?     */
    public Object getPrimaryKeyValue() {
        if (data != null && !data.isEmpty() && pkNames != null && !pkNames.isEmpty()) {
            Map<String, Object> row = data.get(0);
            return row.get(pkNames.get(0));
        }
        return null;
    }
    
    /**
     * 鑾峰彇绗竴涓暟鎹
     */
    public Map<String, Object> getFirstDataRow() {
        if (data != null && !data.isEmpty()) {
            return data.get(0);
        }
        return null;
    }
    
    /**
     * 鑾峰彇绗竴涓棫鏁版嵁琛?     */
    public Map<String, Object> getFirstOldRow() {
        if (old != null && !old.isEmpty()) {
            return old.get(0);
        }
        return null;
    }
    
    /**
     * 鍒ゆ柇鏄惁鏄功绫嶈〃鍙樻洿
     */
    public boolean isBookTable() {
        return "t_book".equals(table);
    }
    
    /**
     * 鍒ゆ柇鏄惁鏄功璇勮〃鍙樻洿
     */
    public boolean isPostTable() {
        return "t_post".equals(table);
    }
    
    /**
     * 鍒ゆ柇鏄惁鏄疘NSERT鎿嶄綔
     */
    public boolean isInsert() {
        return "INSERT".equals(type);
    }
    
    /**
     * 鍒ゆ柇鏄惁鏄疷PDATE鎿嶄綔
     */
    public boolean isUpdate() {
        return "UPDATE".equals(type);
    }
    
    /**
     * 鍒ゆ柇鏄惁鏄疍ELETE鎿嶄綔
     */
    public boolean isDelete() {
        return "DELETE".equals(type);
    }
}