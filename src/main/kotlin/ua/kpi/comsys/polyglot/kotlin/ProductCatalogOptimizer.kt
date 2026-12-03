package ua.kpi.comsys.polyglot.kotlin

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.future
import ua.kpi.comsys.polyglot.java.JavaProductRepository
import ua.kpi.comsys.polyglot.java.PricingSummary
import ua.kpi.comsys.polyglot.java.ProductBatchQuery
import java.math.BigDecimal
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors

/**
 * Calculates the total value of a product batch, reading all prices in parallel.
 * Every coroutine runs on a dispatcher backed by Java virtual threads.
 */
class ProductCatalogOptimizer @JvmOverloads constructor(
    private val repository: JavaProductRepository = JavaProductRepository(),
) : AutoCloseable {

    @Suppress("PropertyName")
    private val LoomDispatcher: ExecutorCoroutineDispatcher =
        Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()

    // Scope for futures returned to Java; cancelled when the optimizer is closed.
    private val scope = CoroutineScope(SupervisorJob() + LoomDispatcher)

    suspend fun calculateBatchValue(
        query: ProductBatchQuery,
        defaultPrice: BigDecimal,
    ): PricingSummary = coroutineScope {
        val prices: List<BigDecimal> = query.productIds()
            .map { id ->
                async(LoomDispatcher) {
                    // findBasePrice() is @Nullable in Java, so Kotlin sees BigDecimal?
                    // and will not compile without this fallback.
                    repository.findBasePrice(id) ?: defaultPrice
                }
            }
            .awaitAll()

        val sum = prices.fold(BigDecimal.ZERO, BigDecimal::add)

        PricingSummary(prices.size, sum, listOf(query.categoryFilter()))
    }

    /**
     * Java-friendly facade. Thanks to @JvmOverloads Java can call it
     * with or without `defaultPrice`.
     *
     * @throws IllegalArgumentException if the input is invalid (checked before anything starts)
     */
    @JvmOverloads
    @Throws(IllegalArgumentException::class)
    fun calculateBatchValueAsync(
        productIds: List<Long>,
        defaultPrice: BigDecimal = BigDecimal.TEN,
    ): CompletableFuture<PricingSummary> {
        require(defaultPrice.signum() >= 0) { "Default price must not be negative: $defaultPrice" }
        require(productIds.all { it > 0 }) { "Product IDs must be positive: $productIds" }

        val query = ProductBatchQuery(productIds, DEFAULT_CATEGORY)
        return scope.future { calculateBatchValue(query, defaultPrice) }
    }

    /** Cancels running work and shuts down the virtual-thread executor. */
    override fun close() {
        scope.cancel()
        LoomDispatcher.close()
    }

    companion object {
        const val DEFAULT_CATEGORY = "ALL"

        /**
         * Static factory: from Java it is `ProductCatalogOptimizer.create()`
         * or `ProductCatalogOptimizer.create(repo)`, without `.Companion`.
         */
        @JvmStatic
        @JvmOverloads
        fun create(repository: JavaProductRepository = JavaProductRepository()): ProductCatalogOptimizer =
            ProductCatalogOptimizer(repository)
    }
}
