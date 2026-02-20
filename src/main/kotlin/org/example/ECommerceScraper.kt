package org.example

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.example.model.Product
import org.example.model.ScrapingResult
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.math.RoundingMode
import java.net.URI

typealias DocumentFetcher = (String) -> Document

class ECommerceScraper(
    private val mainPageUrl: String,
    private val fetchDocument: DocumentFetcher = ::defaultFetchDocument
) {
    private val baseUrl: String = URI(mainPageUrl).let { "${it.scheme}://${it.host}" }
    private val json = Json { prettyPrint = true; encodeDefaults = false }

    fun scrape(): ScrapingResult {
        val productUrls = collectAllProductUrls()
        val products = productUrls.flatMap { scrapeProduct(it) }
        val total = products.sumOf { it.price }.toBigDecimal().setScale(2, RoundingMode.HALF_UP).toDouble()
        return ScrapingResult(results = products, total = total)
    }

    internal fun collectAllProductUrls(): Set<String> {
        val productUrls = mutableSetOf<String>()
        val categoryUrls = discoverLeafCategories()

        for (categoryUrl in categoryUrls) {
            val firstPage = fetchDocument(categoryUrl)
            val pageUrls = mutableSetOf(categoryUrl)
            firstPage.select(".pagination a.page-link").forEach { link ->
                pageUrls.add("$baseUrl${link.attr("href")}")
            }

            for (pageUrl in pageUrls) {
                val doc = fetchDocument(pageUrl)
                doc.select("a.title").forEach { link ->
                    productUrls.add("$baseUrl${link.attr("href")}")
                }
            }
        }

        return productUrls
    }

    internal fun discoverLeafCategories(): Set<String> {
        val leafCategories = mutableSetOf<String>()
        val mainPage = fetchDocument(mainPageUrl)

        val mainCategories = mainPage.select(".category-link")
            .map { "$baseUrl${it.attr("href")}" }

        for (categoryUrl in mainCategories) {
            val categoryPage = fetchDocument(categoryUrl)
            val subcategories = categoryPage.select(".subcategory-link")
                .map { "$baseUrl${it.attr("href")}" }

            if (subcategories.isNotEmpty()) {
                leafCategories.addAll(subcategories)
            } else {
                leafCategories.add(categoryUrl)
            }
        }

        return leafCategories
    }

    internal fun scrapeProduct(url: String): List<Product> {
        val doc = fetchDocument(url)

        val name = doc.selectFirst(".title")?.text()?.trim() ?: "Unknown"
        val description = doc.selectFirst(".description")?.text()?.trim() ?: ""
        val price = doc.selectFirst(".price")?.text()?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull() ?: 0.0

        val hddOptions = doc.select(".swatches button.swatch[value]")
            .map { "${it.attr("value")} GB" }

        val colors = doc.select("select[aria-label='color'] option[value]")
            .map { it.attr("value").lowercase() }
            .filter { it.isNotEmpty() }

        return if (hddOptions.isNotEmpty()) {
            hddOptions.map { hdd ->
                Product(
                    name = "$name $hdd",
                    description = description,
                    price = price,
                    colors = colors.takeIf { it.size > 1 }
                )
            }
        } else {
            listOf(Product(name = name, description = description, price = price, colors = colors.takeIf { it.size > 1 }))
        }
    }

    fun toJson(result: ScrapingResult): String = json.encodeToString(result)
}

private fun defaultFetchDocument(url: String): Document {
    return Jsoup.connect(url)
        .userAgent("Mozilla/5.0")
        .timeout(10000)
        .get()
}
