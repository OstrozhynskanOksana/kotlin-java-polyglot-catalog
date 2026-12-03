package ua.kpi.comsys.java;

import ua.kpi.comsys.polyglot.java.*;
import ua.kpi.comsys.polyglot.kotlin.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class HybridApp {

    public static void main(String[] args) {
        System.out.println("=== Java 25 - Kotlin Polyglot Interop Application ===");

        // 1. Java repository
        var repo = new JavaProductRepository();

        // 2. Kotlin extension function, called as a static method of the generated *Kt class
        String badge = ProductRepositoryExtensionsKt.storeHeader(repo);
        System.out.println("Extension Result: " + badge);

        // 3. Kotlin service, created through the @JvmStatic factory (no .Companion)
        try (var service = ProductCatalogOptimizer.create(repo)) {

            // 4. Async Kotlin facade with the default price (@JvmOverloads)
            // Products 42 and 77 are unknown, so the default price 10 is used for them.
            long start = System.nanoTime();
            CompletableFuture<PricingSummary> future =
                    service.calculateBatchValueAsync(List.of(1L, 2L, 3L, 4L, 5L, 42L, 77L));
            var result = future.join();
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            System.out.println("Processed result; " + result);
            System.out.println("7 lookups of 150-250 ms each finished in " + elapsedMs + " ms (parallel)");

            // Same call with an explicit default price
            var withCustomDefault = service.calculateBatchValueAsync(List.of(1L, 99L), new BigDecimal("500.00")).join();
            System.out.println("Custom default price: " + withCustomDefault);

            // Exception declared with @Throws
            try {
                service.calculateBatchValueAsync(List.of(1L), new BigDecimal("-1"));
            } catch (IllegalArgumentException e) {
                System.out.println("Rejected invalid input: " + e.getMessage());
            }
        }
    }
}
