package com.outsera.challenge.awards.movie;

import java.util.List;
import java.util.Objects;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class MovieRepository {

    private final JdbcTemplate jdbc;

    public MovieRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(int year, String title, String studios, boolean winner, List<String> producers) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("""
                    INSERT INTO movie (release_year, title, studios, winner)
                    VALUES (?, ?, ?, ?)
                    """, new String[]{"ID"});
            statement.setInt(1, year);
            statement.setString(2, title);
            statement.setString(3, studios);
            statement.setBoolean(4, winner);
            return statement;
        }, keyHolder);

        long movieId = Objects.requireNonNull(keyHolder.getKey()).longValue();
        jdbc.batchUpdate("INSERT INTO movie_producer (movie_id, producer) VALUES (?, ?)",
                producers, producers.size(), (statement, producer) -> {
                    statement.setLong(1, movieId);
                    statement.setString(2, producer);
                });
    }

    public void deleteAll() {
        jdbc.update("DELETE FROM movie_producer");
        jdbc.update("DELETE FROM movie");
    }

    public int countMovies() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM movie", Integer.class);
    }

    public int countWinners() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM movie WHERE winner = TRUE", Integer.class);
    }

    public List<WinningCredit> findWinningCredits() {
        return jdbc.query("""
                SELECT mp.producer, m.release_year
                FROM movie m
                JOIN movie_producer mp ON mp.movie_id = m.id
                WHERE m.winner = TRUE
                ORDER BY mp.producer, m.release_year, m.id
                """, (rs, rowNum) -> new WinningCredit(
                rs.getString("producer"), rs.getInt("release_year")));
    }
}
