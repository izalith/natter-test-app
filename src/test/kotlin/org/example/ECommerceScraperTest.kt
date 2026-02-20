package org.example

import org.example.model.Product
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ECommerceScraperTest {

    private fun htmlToDocument(html: String): Document = Jsoup.parse(html)

    @Test
    fun `scrapeProduct extracts basic product info`() {
        val html = """
            <div>
                <h4 class="title">Test Product</h4>
                <p class="description">A great product</p>
                <h4 class="price">$99.99</h4>
            </div>
        """.trimIndent()

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(1, products.size)
        assertEquals("Test Product", products[0].name)
        assertEquals("A great product", products[0].description)
        assertEquals(99.99, products[0].price)
        assertNull(products[0].colors)
    }

    @Test
    fun `scrapeProduct creates separate products for each HDD option`() {
        val html = """
            <div>
                <h4 class="title">Laptop Pro</h4>
                <p class="description">Fast laptop</p>
                <h4 class="price">$999.00</h4>
                <div class="swatches">
                    <button class="swatch" value="128">128</button>
                    <button class="swatch" value="256">256</button>
                    <button class="swatch" value="512">512</button>
                </div>
            </div>
        """.trimIndent()

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(3, products.size)
        assertEquals("Laptop Pro 128 GB", products[0].name)
        assertEquals("Laptop Pro 256 GB", products[1].name)
        assertEquals("Laptop Pro 512 GB", products[2].name)
        products.forEach {
            assertEquals(999.0, it.price)
            assertEquals("Fast laptop", it.description)
        }
    }

    @Test
    fun `scrapeProduct extracts colors when multiple options exist`() {
        val html = """
            <div>
                <h4 class="title">Phone X</h4>
                <p class="description">Smart phone</p>
                <h4 class="price">$599.99</h4>
                <select aria-label="color">
                    <option value="">Select color</option>
                    <option value="Gold">Gold</option>
                    <option value="Silver">Silver</option>
                    <option value="Black">Black</option>
                </select>
            </div>
        """.trimIndent()

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(1, products.size)
        assertEquals(listOf("gold", "silver", "black"), products[0].colors)
    }

    @Test
    fun `scrapeProduct omits colors when only one option exists`() {
        val html = """
            <div>
                <h4 class="title">Phone Y</h4>
                <p class="description">Basic phone</p>
                <h4 class="price">$199.99</h4>
                <select aria-label="color">
                    <option value="">Select color</option>
                    <option value="Black">Black</option>
                </select>
            </div>
        """.trimIndent()

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(1, products.size)
        assertNull(products[0].colors)
    }

    @Test
    fun `scrapeProduct handles product with both HDD and colors`() {
        val html = """
            <div>
                <h4 class="title">Tablet Z</h4>
                <p class="description">Versatile tablet</p>
                <h4 class="price">$449.00</h4>
                <div class="swatches">
                    <button class="swatch" value="64">64</button>
                    <button class="swatch" value="128">128</button>
                </div>
                <select aria-label="color">
                    <option value="">Select color</option>
                    <option value="White">White</option>
                    <option value="Black">Black</option>
                </select>
            </div>
        """.trimIndent()

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(2, products.size)
        assertEquals("Tablet Z 64 GB", products[0].name)
        assertEquals("Tablet Z 128 GB", products[1].name)
        products.forEach {
            assertEquals(listOf("white", "black"), it.colors)
        }
    }

    @Test
    fun `scrapeProduct handles missing fields gracefully`() {
        val html = "<div></div>"

        val scraper = createScraperWithMockedDocument(html)
        val products = scraper.scrapeProduct("http://example.com/product/1")

        assertEquals(1, products.size)
        assertEquals("Unknown", products[0].name)
        assertEquals("", products[0].description)
        assertEquals(0.0, products[0].price)
    }

    @Test
    fun `scrapeProduct parses various price formats`() {
        val testCases = listOf(
            "$1,234.56" to 1234.56,
            "€99.99" to 99.99,
            "1000" to 1000.0,
            "$0.99" to 0.99
        )

        for ((priceText, expected) in testCases) {
            val html = """
                <div>
                    <h4 class="title">Product</h4>
                    <p class="description">Desc</p>
                    <h4 class="price">$priceText</h4>
                </div>
            """.trimIndent()

            val scraper = createScraperWithMockedDocument(html)
            val products = scraper.scrapeProduct("http://example.com/product/1")

            assertEquals(expected, products[0].price, "Failed for price: $priceText")
        }
    }

    @Test
    fun `discoverLeafCategories finds subcategories`() {
        val pages = mapOf(
            "http://example.com/shop" to """
                <nav>
                    <a class="category-link" href="/shop/electronics">Electronics</a>
                    <a class="category-link" href="/shop/clothing">Clothing</a>
                </nav>
            """,
            "http://example.com/shop/electronics" to """
                <nav>
                    <a class="subcategory-link" href="/shop/electronics/phones">Phones</a>
                    <a class="subcategory-link" href="/shop/electronics/laptops">Laptops</a>
                </nav>
            """,
            "http://example.com/shop/clothing" to """
                <nav>
                    <!-- No subcategories -->
                </nav>
            """
        )

        val scraper = ECommerceScraper("http://example.com/shop") { url ->
            htmlToDocument(pages[url] ?: "<html></html>")
        }

        val categories = scraper.discoverLeafCategories()

        assertEquals(
            setOf(
                "http://example.com/shop/electronics/phones",
                "http://example.com/shop/electronics/laptops",
                "http://example.com/shop/clothing"
            ),
            categories
        )
    }

    @Test
    fun `collectAllProductUrls handles pagination`() {
        val pages = mapOf(
            "http://example.com/shop" to """
                <nav><a class="category-link" href="/shop/items">Items</a></nav>
            """,
            "http://example.com/shop/items" to """
                <a class="title" href="/shop/product/1">Product 1</a>
                <a class="title" href="/shop/product/2">Product 2</a>
                <div class="pagination">
                    <a class="page-link" href="/shop/items?page=2">2</a>
                </div>
            """,
            "http://example.com/shop/items?page=2" to """
                <a class="title" href="/shop/product/3">Product 3</a>
            """
        )

        val scraper = ECommerceScraper("http://example.com/shop") { url ->
            htmlToDocument(pages[url] ?: "<html></html>")
        }

        val productUrls = scraper.collectAllProductUrls()

        assertEquals(
            setOf(
                "http://example.com/shop/product/1",
                "http://example.com/shop/product/2",
                "http://example.com/shop/product/3"
            ),
            productUrls
        )
    }

    @Test
    fun `toJson produces valid JSON output`() {
        val scraper = ECommerceScraper("http://example.com") { Jsoup.parse("") }
        val result = org.example.model.ScrapingResult(
            results = listOf(
                Product("Test", "Desc", 10.0, null),
                Product("Test2", "Desc2", 20.0, listOf("red", "blue"))
            ),
            total = 30.0
        )

        val json = scraper.toJson(result)

        assert(json.contains("\"name\": \"Test\""))
        assert(json.contains("\"total\": 30.0"))
        assert(json.contains("\"colors\": ["))
        assert(!json.contains("\"colors\": null"))
    }

    @Test
    fun `scrape integrates all steps correctly`() {
        val pages = mapOf(
            "http://example.com/shop" to """
                <nav><a class="category-link" href="/shop/products">Products</a></nav>
            """,
            "http://example.com/shop/products" to """
                <a class="title" href="/shop/product/1">Item 1</a>
            """,
            "http://example.com/shop/product/1" to """
                <h4 class="title">Widget</h4>
                <p class="description">A widget</p>
                <h4 class="price">$25.50</h4>
            """
        )

        val scraper = ECommerceScraper("http://example.com/shop") { url ->
            htmlToDocument(pages[url] ?: "<html></html>")
        }

        val result = scraper.scrape()

        assertEquals(1, result.results.size)
        assertEquals("Widget", result.results[0].name)
        assertEquals(25.50, result.total)
    }

    private fun createScraperWithMockedDocument(html: String): ECommerceScraper {
        return ECommerceScraper("http://example.com") { htmlToDocument(html) }
    }
}
