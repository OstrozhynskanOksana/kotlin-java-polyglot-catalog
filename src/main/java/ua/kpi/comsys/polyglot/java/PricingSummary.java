package ua.kpi.comsys.polyglot.java;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record PricingSummary(
        int processedCount,
        BigDecimal totalCatalogValue,
        List<String> categories
) {

    public PricingSummary {
        if (processedCount < 0) {
            throw new IllegalArgumentException("Processed count must not be negative");
        }
        Objects.requireNonNull(totalCatalogValue, "Total catalog value required");
        categories = List.copyOf(categories);
    }
}
