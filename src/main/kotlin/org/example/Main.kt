package org.example

fun main(args: Array<String>) {
    val mainPageUrl = args.firstOrNull() ?: "https://webscraper.io/test-sites/e-commerce/static"
    val scraper = ECommerceScraper(mainPageUrl)
    System.err.println("Scraping $mainPageUrl...")
    val result = scraper.scrape()
    System.err.println("Scraped ${result.results.size} products")
    println(scraper.toJson(result))
}
