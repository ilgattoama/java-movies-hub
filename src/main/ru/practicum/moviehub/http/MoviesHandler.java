package ru.practicum.moviehub.http;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.NewMovieRequest;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        if ("/movies".equals(path) || "/movies/".equals(path)) {
            handleCollection(ex, method);
            return;
        }

        if (path.startsWith("/movies/")) {
            handleItem(ex, method, path);
            return;
        }

        sendError(ex, 404, "Ресурс не найден");
    }

    private void handleCollection(HttpExchange ex, String method) throws IOException {
        switch (method) {
            case "GET" -> handleGetAll(ex);
            case "POST" -> handleCreate(ex);
            default -> sendError(ex, 405, "Method Not Allowed");
        }
    }

    private void handleItem(HttpExchange ex, String method, String path) throws IOException {
        String idPart = path.substring("/movies/".length());

        if (idPart.isBlank() || idPart.contains("/")) {
            sendError(ex, 400, "Некорректный ID");
            return;
        }

        long id;
        try {
            id = Long.parseLong(idPart);
        } catch (NumberFormatException e) {
            sendError(ex, 400, "Некорректный ID");
            return;
        }

        switch (method) {
            case "GET" -> handleGetById(ex, id);
            case "DELETE" -> handleDelete(ex, id);
            default -> sendError(ex, 405, "Method Not Allowed");
        }
    }

    private void handleGetAll(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();

        if (query == null || query.isBlank()) {
            sendJson(ex, 200, store.findAll());
            return;
        }

        Integer year = parseYearQuery(query);
        if (year == null) {
            sendError(ex, 400, "Некорректный параметр запроса — 'year'");
            return;
        }

        sendJson(ex, 200, store.findByYear(year));
    }

    private Integer parseYearQuery(String query) {
        String[] parts = query.split("&");
        String yearValue = null;

        for (String part : parts) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && pair[0].equals("year")) {
                yearValue = pair[1];
            } else if (pair[0].equals("year")) {
                yearValue = "";
            } else {
                return null;
            }
        }

        if (yearValue == null) {
            return null;
        }

        try {
            return Integer.parseInt(yearValue);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void handleCreate(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            sendError(ex, 415, "Unsupported Media Type");
            return;
        }

        String body = readRequestBody(ex);
        NewMovieRequest request;
        try {
            request = GSON.fromJson(body, NewMovieRequest.class);
        } catch (JsonSyntaxException e) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        if (request == null) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        List<String> details = validate(request);
        if (!details.isEmpty()) {
            sendError(ex, 422, "Ошибка валидации", details);
            return;
        }

        Movie created = store.add(request.getTitle().trim(), request.getYear());
        sendJson(ex, 201, created);
    }

    private List<String> validate(NewMovieRequest request) {
        List<String> details = new ArrayList<>();

        String title = request.getTitle();
        Integer year = request.getYear();

        if (title == null || title.isBlank()) {
            details.add("название не должно быть пустым");
        } else if (title.length() > 100) {
            details.add("длина названия не должна превышать 100 символов");
        }

        int maxYear = Year.now().getValue() + 1;
        if (year == null || year < 1888 || year > maxYear) {
            details.add("год должен быть между 1888 и " + maxYear);
        }

        return details;
    }

    private void handleGetById(HttpExchange ex, long id) throws IOException {
        Movie movie = store.findById(id);
        if (movie == null) {
            sendError(ex, 404, "Фильм не найден");
            return;
        }

        sendJson(ex, 200, movie);
    }

    private void handleDelete(HttpExchange ex, long id) throws IOException {
        boolean deleted = store.delete(id);
        if (!deleted) {
            sendError(ex, 404, "Фильм не найден");
            return;
        }

        sendNoContent(ex);
    }
}