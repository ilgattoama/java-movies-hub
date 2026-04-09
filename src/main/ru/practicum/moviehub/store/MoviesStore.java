package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MoviesStore {
    private final Map<Long, Movie> movies = new HashMap<>();
    private long nextId = 1;

    public synchronized List<Movie> findAll() {
        return movies.values().stream()
                .sorted(Comparator.comparingLong(Movie::getId))
                .toList();
    }

    public synchronized List<Movie> findByYear(int year) {
        return movies.values().stream()
                .filter(movie -> movie.getYear() == year)
                .sorted(Comparator.comparingLong(Movie::getId))
                .toList();
    }

    public synchronized Movie add(String title, int year) {
        Movie movie = new Movie(nextId++, title, year);
        movies.put(movie.getId(), movie);
        return movie;
    }

    public synchronized Movie findById(long id) {
        return movies.get(id);
    }

    public synchronized boolean delete(long id) {
        return movies.remove(id) != null;
    }

    public synchronized void clear() {
        movies.clear();
        nextId = 1;
    }
}