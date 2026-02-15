package com.nanobot.agent.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Web operations tool
 * Supports web search and web fetching
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebTool implements Tool {

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String BRAVE_SEARCH_API = "https://api.search.brave.com/res/v1/web/search";

    @Override
    public String getName() {
        return "web";
    }

    @Override
    public String getDescription() {
        return "Perform web search and fetch web pages";
    }

    @Override
    public String getParameters() {
        return """
                {
                  "type": "object",
                  "properties": {
                    "action": {
                      "type": "string",
                      "enum": ["search", "fetch"],
                      "description": "The web operation to perform"
                    },
                    "query": {
                      "type": "string",
                      "description": "Search query (for search action) or URL (for fetch action)"
                    },
                    "count": {
                      "type": "number",
                      "description": "Number of results to return (for search action, default 5)"
                    },
                    "format": {
                      "type": "string",
                      "enum": ["text", "html", "markdown"],
                      "description": "Output format (for fetch action, default text)"
                    },
                    "selector": {
                      "type": "string",
                      "description": "CSS selector to extract specific elements (for fetch action)"
                    }
                  },
                  "required": ["action", "query"]
                }
                """;
    }

    @Override
    public List<String> validateParams(Map<String, Object> parameters) {
        List<String> errors = new ArrayList<>();

        String action = (String) parameters.get("action");
        String query = (String) parameters.get("query");

        if (action == null || action.isEmpty()) {
            errors.add("action is required");
        }

        if (query == null || query.isEmpty()) {
            errors.add("query is required");
        }

        return errors;
    }

    @Override
    public reactor.core.publisher.Mono<String> execute(Map<String, Object> parameters) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            String action = (String) parameters.get("action");

            return switch (action.toLowerCase()) {
                case "search" -> webSearch(parameters);
                case "fetch" -> webFetch(parameters);
                default -> "Error: Unknown action: " + action;
            };

        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .doOnError(e -> log.error("WebTool error: {}", e.getMessage()));
    }

    @Override
    public String getCategory() {
        return "web";
    }

    /**
     * Perform web search using Brave Search API
     */
    private String webSearch(Map<String, Object> parameters) {
        String query = (String) parameters.get("query");
        Integer count = (Integer) parameters.get("count");
        int resultCount = count != null ? count : 5;

        String apiKey = System.getenv("BRAVE_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) {
            return """
                    Error: BRAVE_API_KEY environment variable not set.
                    Please set the Brave Search API key to use web search.
                    Get an API key at: https://api.search.brave.com/app/keys
                    """;
        }

        try {
            String url = String.format("%s?q=%s&count=%d", BRAVE_SEARCH_API,
                    java.net.URLEncoder.encode(query, "UTF-8"), resultCount);

            Request request = new Request.Builder()
                    .url(url)
                    .addHeader("Accept", "application/json")
                    .addHeader("Accept-Encoding", "gzip")
                    .addHeader("X-Subscription-Token", apiKey)
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    return "Error: Search API request failed: " + response.code() + " " + response.message();
                }

                String responseBody = response.body().string();
                JsonNode root = objectMapper.readTree(responseBody);

                JsonNode webResults = root.path("web").path("results");
                if (webResults.isMissingNode() || !webResults.isArray()) {
                    return "No search results found for query: " + query;
                }

                StringBuilder sb = new StringBuilder();
                sb.append("Search results for: ").append(query).append("\n\n");

                for (int i = 0; i < webResults.size() && i < resultCount; i++) {
                    JsonNode result = webResults.get(i);
                    sb.append(String.format("%d. %s\n", i + 1, result.path("title").asText()));
                    sb.append(String.format("   %s\n", result.path("url").asText()));
                    sb.append(String.format("   %s\n\n", result.path("description").asText()));
                }

                return sb.toString();

            }

        } catch (IOException e) {
            return "Error performing web search: " + e.getMessage();
        }
    }

    /**
     * Fetch a web page
     */
    private String webFetch(Map<String, Object> parameters) {
        String query = (String) parameters.get("query");
        String format = (String) parameters.getOrDefault("format", "text");
        String selector = (String) parameters.get("selector");

        // Ensure query is a valid URL
        String url = query;
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }

        try {
            Request request = new Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (compatible; Nanobot/1.0)")
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    return "Error: Failed to fetch URL: " + response.code() + " " + response.message();
                }

                String html = response.body().string();
                Document doc = Jsoup.parse(html);

                // Extract specific elements if selector is provided
                if (selector != null && !selector.isEmpty()) {
                    Elements elements = doc.select(selector);
                    if (elements.isEmpty()) {
                        return "No elements found matching selector: " + selector;
                    }
                    return elements.text();
                }

                // Format output
                return switch (format.toLowerCase()) {
                    case "html" -> html;
                    case "markdown" -> htmlToMarkdown(doc);
                    case "text" -> extractText(doc);
                    default -> extractText(doc);
                };

            }

        } catch (IOException e) {
            return "Error fetching web page: " + e.getMessage();
        }
    }

    /**
     * Extract text content from HTML
     */
    private String extractText(Document doc) {
        // Remove script and style elements
        doc.select("script, style, nav, footer, header").remove();

        String text = doc.body().text();

        // Clean up whitespace
        return text.replaceAll("\\s+", " ").trim();
    }

    /**
     * Convert HTML to Markdown
     */
    private String htmlToMarkdown(Document doc) {
        StringBuilder md = new StringBuilder();

        // Title
        String title = doc.title();
        if (!title.isEmpty()) {
            md.append("# ").append(title).append("\n\n");
        }

        // Headers
        doc.select("h1, h2, h3, h4, h5, h6").forEach(h -> {
            String level = "#".repeat(Integer.parseInt(h.tagName().substring(1)));
            md.append(level).append(" ").append(h.text()).append("\n\n");
        });

        // Paragraphs
        doc.select("p").forEach(p -> {
            md.append(p.text()).append("\n\n");
        });

        // Links
        doc.select("a[href]").forEach(a -> {
            String href = a.attr("href");
            String text = a.text();
            md.append(String.format("[%s](%s)", text, href)).append("\n\n");
        });

        // Lists
        doc.select("ul, ol").forEach(list -> {
            String tagName = list.tagName();
            doc.select(tagName + " > li").forEach(li -> {
                if ("ul".equals(tagName)) {
                    md.append("- ").append(li.text()).append("\n");
                } else {
                    md.append("1. ").append(li.text()).append("\n");
                }
            });
            md.append("\n");
        });

        // Code blocks
        doc.select("pre code").forEach(code -> {
            md.append("```\n").append(code.text()).append("\n```\n\n");
        });

        // Inline code
        doc.select("code").forEach(code -> {
            if (code.parent().tagName().equals("pre")) {
                return; // Skip code blocks
            }
            String text = code.text();
            md.append("`").append(text).append("`");
        });

        // Tables (simple)
        doc.select("table").forEach(table -> {
            table.select("tr").forEach((row, i) -> {
                row.select("th, td").forEach(cell -> {
                    md.append("| ").append(cell.text()).append(" ");
                });
                md.append("|\n");
                if (i == 0) {
                    row.select("th, td").forEach(cell -> {
                        md.append("|---");
                    });
                    md.append("|\n");
                }
            });
            md.append("\n");
        });

        return md.toString();
    }

    /**
     * Get links from a page
     */
    public reactor.core.publisher.Mono<List<String>> extractLinks(String url) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            Request request = new Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (compatible; Nanobot/1.0)")
                    .build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    return List.of();
                }

                String html = response.body().string();
                Document doc = Jsoup.parse(html);

                return doc.select("a[href]").stream()
                        .map(a -> a.attr("abs:href"))
                        .distinct()
                        .toList();

            }
        }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic());
    }

    /**
     * Validate URL
     */
    public boolean isValidUrl(String url) {
        try {
            new java.net.URL(url);
            return true;
        } catch (java.net.MalformedURLException e) {
            return false;
        }
    }
}
