package ua.kpi.comsys.polyglot.java;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Simulated product database. Every lookup is a blocking call that takes 150-250 ms.
 */
public class JavaProductRepository {

    public static final long MIN_DELAY_MS = 150;
    public static final long MAX_DELAY_MS = 250;

    private final Map<Long, BigDecimal> basePrices;

    public JavaProductRepository() {
        this(Map.of(
                1L, new BigDecimal("1299.99"),
                2L, new BigDecimal("849.50"),
                3L, new BigDecimal("199.00"),
                4L, new BigDecimal("54.90"),
                5L, new BigDecimal("2499.00"),
                6L, new BigDecimal("15.75"),
                7L, new BigDecimal("349.99"),
                8L, new BigDecimal("89.00")
        ));
    }

    public JavaProductRepository(Map<Long, BigDecimal> basePrices) {
        this.basePrices = Map.copyOf(basePrices);
    }

    /**
     * Returns the base price of a product, or {@code null} if the product is unknown.
     */
    public @Nullable BigDecimal findBasePrice(long productId) {
        simulateIoDelay();
        return basePrices.get(productId);
    }

    public String getStoreLocation() {
        return "KPI-COMSYS-MAIN";
    }

    private static void simulateIoDelay() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(MIN_DELAY_MS, MAX_DELAY_MS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Price lookup was interrupted", e);
        }
    }
}
