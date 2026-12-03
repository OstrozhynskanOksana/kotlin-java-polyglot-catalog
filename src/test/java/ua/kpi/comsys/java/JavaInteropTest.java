package ua.kpi.comsys.java;

import org.junit.jupiter.api.Test;
import ua.kpi.comsys.polyglot.java.JavaProductRepository;
import ua.kpi.comsys.polyglot.java.PricingSummary;
import ua.kpi.comsys.polyglot.java.ProductBatchQuery;
import ua.kpi.comsys.polyglot.kotlin.ProductCatalogOptimizer;
import ua.kpi.comsys.polyglot.kotlin.ProductRepositoryExtensionsKt;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Checks that the Kotlin code can be used from Java in an idiomatic way.
 */
class JavaInteropTest {

    private final JavaProductRepository repo = new JavaProductRepository(Map.of(
            1L, new BigDecimal("100.00"),
            2L, new BigDecimal("200.00")));

    @Test
    void extensionFunctionIsStaticMethodOfKtClass() {
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>", ProductRepositoryExtensionsKt.storeHeader(repo));
    }

    @Test
    void staticFactoryWorksWithoutCompanion() {
        try (ProductCatalogOptimizer withRepo = ProductCatalogOptimizer.create(repo);
             ProductCatalogOptimizer withDefaults = ProductCatalogOptimizer.create()) {
            assertEquals(2, withRepo.calculateBatchValueAsync(List.of(1L, 2L)).join().processedCount());
            assertEquals(1, withDefaults.calculateBatchValueAsync(List.of(1L)).join().processedCount());
        }
    }

    @Test
    void overloadUsesDefaultPriceTen() {
        try (var service = ProductCatalogOptimizer.create(repo)) {
            PricingSummary summary = service.calculateBatchValueAsync(List.of(1L, 3L)).join();
            assertEquals(new BigDecimal("110.00"), summary.totalCatalogValue());
        }
    }

    @Test
    void overloadWithExplicitDefaultPrice() {
        try (var service = ProductCatalogOptimizer.create(repo)) {
            PricingSummary summary = service.calculateBatchValueAsync(List.of(2L, 3L), new BigDecimal("50.00")).join();
            assertEquals(new BigDecimal("250.00"), summary.totalCatalogValue());
        }
    }

    @Test
    void invalidInputThrowsIllegalArgumentException() {
        try (var service = ProductCatalogOptimizer.create(repo)) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.calculateBatchValueAsync(List.of(1L), new BigDecimal("-1")));
        }
    }

    @Test
    void repositoryReturnsNullForUnknownProduct() {
        assertNull(repo.findBasePrice(404L));
    }

    @Test
    void queryRecordValidatesAndCopiesInput() {
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(null, "ALL"));
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(List.of(1L), null));
        assertThrows(NullPointerException.class, () -> new ProductBatchQuery(Arrays.asList(1L, null), "ALL"));

        List<Long> ids = new ArrayList<>(List.of(1L, 2L));
        ProductBatchQuery query = new ProductBatchQuery(ids, "ALL");
        ids.add(3L);
        assertEquals(List.of(1L, 2L), query.productIds());
        assertThrows(UnsupportedOperationException.class, () -> query.productIds().add(4L));
    }

    @Test
    void summaryRecordValidatesInput() {
        assertThrows(IllegalArgumentException.class,
                () -> new PricingSummary(-1, BigDecimal.ZERO, List.of()));
        assertThrows(NullPointerException.class,
                () -> new PricingSummary(0, null, List.of()));
    }
}
