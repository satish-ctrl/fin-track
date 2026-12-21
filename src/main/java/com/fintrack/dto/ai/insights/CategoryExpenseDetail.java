package com.fintrack.dto.ai.insights;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryExpenseDetail {
    private Long categoryId;
    private String categoryName;
    private BigDecimal amount;
    private Double percentage;
    private long transactionCount;
}

