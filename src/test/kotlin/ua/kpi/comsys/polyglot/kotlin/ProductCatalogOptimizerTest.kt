package ua.kpi.comsys.polyglot.kotlin

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.ProductBatchQuery
import java.math.BigDecimal
import java.util.concurrent.ConcurrentLinkedQueue

class ProductCatalogOptimizerTest {

    private val prices = mapOf(
        1L to BigDecimal("100.00"),
        2L to BigDecimal("250.50"),
        3L to BigDecimal("49.50"),
    )

    @Test
    fun `sums known prices and uses default price for unknown products`() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValue(
                ProductBatchQuery(listOf(1L, 2L, 3L, 999L), "ELECTRONICS"),
                BigDecimal("20.00"),
            )

            assertEquals(4, summary.processedCount())
            assertEquals(BigDecimal("420.00"), summary.totalCatalogValue())
            assertEquals(listOf("ELECTRONICS"), summary.categories())
        }
    }

    @Test
    fun `empty batch gives zero total`() = runBlocking {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValue(ProductBatchQuery(emptyList(), "ALL"), BigDecimal.TEN)

            assertEquals(0, summary.processedCount())
            assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalCatalogValue()))
        }
    }

    @Test
    fun `lookups run in parallel on virtual threads`() = runBlocking {
        val threads = ConcurrentLinkedQueue<Thread>()
        val recordingRepository = object : JavaProductRepository(prices) {
            override fun findBasePrice(productId: Long): BigDecimal? {
                threads.add(Thread.currentThread())
                return super.findBasePrice(productId)
            }
        }

        ProductCatalogOptimizer(recordingRepository).use { optimizer ->
            val ids = (1L..20L).toList()
            val start = System.nanoTime()
            val summary = optimizer.calculateBatchValue(ProductBatchQuery(ids, "ALL"), BigDecimal.ONE)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000

            assertEquals(20, summary.processedCount())
            assertTrue(threads.all { it.isVirtual }, "all lookups must run on virtual threads")
            // 20 sequential lookups would take at least 3 seconds
            assertTrue(elapsedMs < 1_000, "took $elapsedMs ms")
        }
    }

    @Test
    fun `async facade completes with the same result`() {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            val summary = optimizer.calculateBatchValueAsync(listOf(1L, 2L, 7L)).join()

            assertEquals(3, summary.processedCount())
            assertEquals(BigDecimal("360.50"), summary.totalCatalogValue())
            assertEquals(listOf(ProductCatalogOptimizer.DEFAULT_CATEGORY), summary.categories())
        }
    }

    @Test
    fun `async facade rejects invalid input before starting work`() {
        ProductCatalogOptimizer(JavaProductRepository(prices)).use { optimizer ->
            assertThrows(IllegalArgumentException::class.java) {
                optimizer.calculateBatchValueAsync(listOf(1L), BigDecimal("-5"))
            }
            assertThrows(IllegalArgumentException::class.java) {
                optimizer.calculateBatchValueAsync(listOf(1L, 0L))
            }
        }
    }

    @Test
    fun `extension function builds store header`() {
        assertEquals("<< STORE: KPI-COMSYS-MAIN >>", JavaProductRepository().storeHeader())
    }
}
