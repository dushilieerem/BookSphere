package com.booksphere.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiAnalysisMessage implements Serializable {
    private Long bookId;
    private Long userId;
    private String messageId;
    private Integer retryCount = 0;
}