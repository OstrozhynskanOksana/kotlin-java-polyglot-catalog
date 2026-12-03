package ua.kpi.comsys.polyglot.kotlin

import ua.kpi.comsys.polyglot.java.JavaProductRepository

/**
 * Extension function for the Java repository.
 * From Java it is a static method: `ProductRepositoryExtensionsKt.storeHeader(repo)`.
 */
fun JavaProductRepository.storeHeader(): String = "<< STORE: ${getStoreLocation()} >>"
