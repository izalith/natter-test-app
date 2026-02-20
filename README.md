# E-Commerce Scraper

A CLI application written in **Kotlin** that scrapes product data from an e-commerce test site and outputs JSON.

## Usage

```bash
# Run with default URL
./gradlew run

# Run with custom URL
./gradlew run --args="https://webscraper.io/test-sites/e-commerce/static"
```

## Output

```json
{
  "results": [
    {
      "name": "Dell Latitude 5480 128 GB",
      "description": "Dell Latitude 5480, 14\" FHD...",
      "price": 1310.39
    },
    {
      "name": "Samsung Galaxy",
      "description": "5 mpx. Android 5.0",
      "price": 93.99,
      "colors": ["gold", "white", "black"]
    }
  ],
  "total": 229863.03
}
```

## Design Decisions & Trade-offs

### Current Approach: Simple Sequential Scraping

The implementation prioritizes **simplicity and correctness** over performance:

- **Sequential HTTP requests**: Each page is fetched one at a time
- **In-memory aggregation**: All products are collected in memory before output
- **No caching**: Every run fetches all pages from scratch
- **No retry logic**: Failed requests are silently skipped

This works well for the test site (~100 unique products, ~370 with variants) but **does not scale** for larger datasets.

## Suggested Performance improvements for larger datasets:
- Concurrent Scraping using Kotlin coroutines
- Map-Reduce Pattern to split into phases for better resource utilization
- Distributed Processing with Message queue, worker pool, Shared storage, Orchestration

###  Additional Improvements

- Retry with exponential backoff: Handle transient failures
- HTML parsing resilience: Handle malformed pages gracefully
- Metrics & monitoring: Track success rates, latencies
- Rate Limiting & Politeness to avoid getting blocked by target servers

## Technology Choices

| Component | Choice | Alternatives |
|-----------|--------|--------------|
| HTTP client | Jsoup | Ktor Client, OkHttp |
| JSON | kotlinx.serialization | Gson, Jackson |
| Concurrency | Kotlin Coroutines | Java ExecutorService |
| Build | Gradle | Maven |
