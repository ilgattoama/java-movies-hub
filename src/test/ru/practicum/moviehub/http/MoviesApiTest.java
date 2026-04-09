package ru.practicum.moviehub.http;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.http.MoviesServer;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static MoviesServer server;
    private static MoviesStore store;
    private static HttpClient client;

    @BeforeAll
    static void beforeAll() {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @AfterAll
    static void afterAll() {
        if (server != null) {
            server.stop();
        }
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> resp = sendGet("/movies");

        assertEquals(200, resp.statusCode());
        assertJsonContentType(resp);
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void postMovies_withValidBody_createsMovie() throws Exception {
        String json = """
                {
                  "title": "Interstellar",
                  "year": 2014
                }
                """;

        HttpResponse<String> resp = sendPost("/movies", json, "application/json");

        assertEquals(201, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"id\":1"));
        assertTrue(resp.body().contains("\"title\":\"Interstellar\""));
        assertTrue(resp.body().contains("\"year\":2014"));
    }

    @Test
    void getMovies_afterCreate_returnsListWithMovie() throws Exception {
        sendPost("/movies", """
                {"title":"Interstellar","year":2014}
                """, "application/json");

        HttpResponse<String> resp = sendGet("/movies");

        assertEquals(200, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"title\":\"Interstellar\""));
    }

    @Test
    void postMovies_withBlankTitle_returns422() throws Exception {
        HttpResponse<String> resp = sendPost("/movies", """
                {"title":"   ","year":2014}
                """, "application/json");

        assertEquals(422, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"error\":\"Ошибка валидации\""));
        assertTrue(resp.body().contains("название не должно быть пустым"));
    }

    @Test
    void postMovies_withTooLongTitle_returns422() throws Exception {
        String longTitle = "A".repeat(101);
        HttpResponse<String> resp = sendPost("/movies",
                "{\"title\":\"" + longTitle + "\",\"year\":2014}",
                "application/json");

        assertEquals(422, resp.statusCode());
        assertTrue(resp.body().contains("длина названия не должна превышать 100 символов"));
    }

    @Test
    void postMovies_withInvalidYear_returns422() throws Exception {
        int invalidYear = 1800;
        HttpResponse<String> resp = sendPost("/movies",
                "{\"title\":\"Test\",\"year\":" + invalidYear + "}",
                "application/json");

        assertEquals(422, resp.statusCode());
        assertTrue(resp.body().contains("\"error\":\"Ошибка валидации\""));
        assertTrue(resp.body().contains("год должен быть между 1888"));
    }

    @Test
    void postMovies_withWrongContentType_returns415() throws Exception {
        HttpResponse<String> resp = sendPost("/movies",
                "{\"title\":\"Test\",\"year\":2014}",
                "text/plain");

        assertEquals(415, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Unsupported Media Type"));
    }

    @Test
    void postMovies_withInvalidJson_returns400() throws Exception {
        HttpResponse<String> resp = sendPost("/movies",
                "{\"title\":\"Test\",\"year\":}",
                "application/json");

        assertEquals(400, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Некорректный JSON"));
    }

    @Test
    void getMovieById_whenExists_returnsMovie() throws Exception {
        sendPost("/movies", """
                {"title":"Interstellar","year":2014}
                """, "application/json");

        HttpResponse<String> resp = sendGet("/movies/1");

        assertEquals(200, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"id\":1"));
        assertTrue(resp.body().contains("\"title\":\"Interstellar\""));
    }

    @Test
    void getMovieById_whenNotFound_returns404() throws Exception {
        HttpResponse<String> resp = sendGet("/movies/999");

        assertEquals(404, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Фильм не найден"));
    }

    @Test
    void getMovieById_whenIdIsNotNumber_returns400() throws Exception {
        HttpResponse<String> resp = sendGet("/movies/abc");

        assertEquals(400, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Некорректный ID"));
    }

    @Test
    void deleteMovie_whenExists_returns204() throws Exception {
        sendPost("/movies", """
                {"title":"Interstellar","year":2014}
                """, "application/json");

        HttpResponse<String> resp = sendDelete("/movies/1");

        assertEquals(204, resp.statusCode());
    }

    @Test
    void deleteMovie_whenNotFound_returns404() throws Exception {
        HttpResponse<String> resp = sendDelete("/movies/999");

        assertEquals(404, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Фильм не найден"));
    }

    @Test
    void deleteMovie_whenIdIsNotNumber_returns400() throws Exception {
        HttpResponse<String> resp = sendDelete("/movies/abc");

        assertEquals(400, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Некорректный ID"));
    }

    @Test
    void getMovies_withYearFilter_returnsMoviesOfThatYear() throws Exception {
        sendPost("/movies", """
                {"title":"Interstellar","year":2014}
                """, "application/json");
        sendPost("/movies", """
                {"title":"Dune","year":2021}
                """, "application/json");

        HttpResponse<String> resp = sendGet("/movies?year=2014");

        assertEquals(200, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"title\":\"Interstellar\""));
        assertTrue(!resp.body().contains("\"title\":\"Dune\""));
    }

    @Test
    void getMovies_withYearFilter_whenNoMovies_returnsEmptyArray() throws Exception {
        sendPost("/movies", """
                {"title":"Dune","year":2021}
                """, "application/json");

        HttpResponse<String> resp = sendGet("/movies?year=2014");

        assertEquals(200, resp.statusCode());
        assertJsonContentType(resp);
        assertEquals("[]", resp.body().trim());
    }

    @Test
    void getMovies_withInvalidYearFilter_returns400() throws Exception {
        HttpResponse<String> resp = sendGet("/movies?year=abc");

        assertEquals(400, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Некорректный параметр запроса"));
    }

    @Test
    void unsupportedMethod_returns405() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .PUT(HttpRequest.BodyPublishers.ofString("""
                        {"title":"Test","year":2014}
                        """, StandardCharsets.UTF_8))
                .header("Content-Type", "application/json")
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(405, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("Method Not Allowed"));
    }

    @Test
    void postMovies_withYearGreaterThanCurrentPlusOne_returns422() throws Exception {
        int invalidYear = Year.now().getValue() + 2;

        HttpResponse<String> resp = sendPost("/movies",
                "{\"title\":\"Future\",\"year\":" + invalidYear + "}",
                "application/json");

        assertEquals(422, resp.statusCode());
        assertJsonContentType(resp);
        assertTrue(resp.body().contains("\"error\":\"Ошибка валидации\""));
    }

    private static void assertJsonContentType(HttpResponse<String> resp) {
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue);
    }

    private HttpResponse<String> sendGet(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .GET()
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendDelete(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .DELETE()
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendPost(String path, String json, String contentType) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}