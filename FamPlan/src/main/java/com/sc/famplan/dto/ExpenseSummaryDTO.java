package com.sc.famplan.dto;

import java.util.List;

public record ExpenseSummaryDTO(Double totalAmount, List<CategorySummaryDTO> categories) {
}
