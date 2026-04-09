package ru.practicum.moviehub;

import ru.practicum.moviehub.http.MoviesServer;
import ru.practicum.moviehub.store.MoviesStore;

public class MovieHubApp {
    public static void main(String[] args) {
        MoviesStore store = new MoviesStore();
        MoviesServer server = new MoviesServer(store, 8080);
        server.start();
    }
}