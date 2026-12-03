# Java 25 and Kotlin Polyglot Interop

Lab work #5: two-way binary and syntactic interop between Java 25 LTS and Kotlin.

The project is a product catalog optimizer built from two layers. The low-level layer is written in Java: immutable records (`ProductBatchQuery`, `PricingSummary`) with validation in compact constructors, and `JavaProductRepository`, which simulates a database where every price lookup blocks for 150–250 ms and returns `null` for unknown products. The high-level layer is written in Kotlin: `ProductCatalogOptimizer` takes a batch of product ids, reads all prices in parallel with coroutines and returns the total catalog value. A Java client, `HybridApp`, uses the Kotlin code the same way it would use any Java library.

## Variant

The variant is `V = N mod 3`, where N is the student's number in the group list. With N = 14, `V = 14 mod 3 = 2`, which is the dynamic catalog and pricing optimizer task.

## How the interop works

The Java package `ua.kpi.comsys.polyglot.java` is marked with JSpecify `@NullMarked` in `package-info.java`, so every type is non-null unless it is annotated with `@Nullable`. Only `findBasePrice()` returns `@Nullable BigDecimal`. The Kotlin compiler runs with `-Xjspecify-annotations=strict`, so Kotlin sees this value as `BigDecimal?` and the code does not compile unless the `null` is handled. The service handles it with the Elvis operator and falls back to the default price.

All coroutines run on a dispatcher created from `Executors.newVirtualThreadPerTaskExecutor().asCoroutineDispatcher()`. Inside `coroutineScope`, every product id gets its own `async` block and the results are joined with `awaitAll()`, so a batch of seven lookups finishes in about 250 ms instead of 1.4 s.

For Java clients the service provides `calculateBatchValueAsync()`, which returns a `CompletableFuture`. It is annotated with `@JvmOverloads`, so Java can omit the default price, and with `@Throws(IllegalArgumentException::class)`, because invalid input is rejected before any work starts. The `@JvmStatic` factory `ProductCatalogOptimizer.create(repo)` lets Java create the service without going through `.Companion`. The service is `AutoCloseable` and shuts down its virtual-thread executor on close. The extension function `JavaProductRepository.storeHeader()` is called from Java as the static method `ProductRepositoryExtensionsKt.storeHeader(repo)`.

## Running

JDK 25 is required. The build uses the Gradle wrapper with the version catalog in `gradle/libs.versions.toml` (Kotlin 2.5, kotlinx-coroutines, JSpecify, JUnit).

Run the tests (Kotlin tests for the coroutine logic and Java tests for the interop):

```bash
./gradlew test
```

Run the Java client:

```bash
./gradlew run
```

Example output:

```
=== Java 25 - Kotlin Polyglot Interop Application ===
Extension Result: << STORE: KPI-COMSYS-MAIN >>
Processed result; PricingSummary[processedCount=7, totalCatalogValue=4922.39, categories=[ALL]]
7 lookups of 150-250 ms each finished in 283 ms (parallel)
```

To check that the Kotlin classes are compiled to Java 25 bytecode, build the project and run `javap`:

```bash
./gradlew build
javap -v build/classes/kotlin/main/ua/kpi/comsys/polyglot/kotlin/*.class | grep "major version"
```

Every class reports `major version: 69`, which corresponds to Java 25.
