package com.outsera.challenge.awards;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:original_tests")
class OriginalDatasetIntegrationTest {

    @Autowired
    private TestRestTemplate http;
    @Autowired
    private ObjectMapper mapper;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void importsAllMoviesAndPreservesWinnerFlag() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie", Integer.class)).isEqualTo(206);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie WHERE winner = TRUE", Integer.class))
                .isEqualTo(42);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie_producer", Integer.class)).isEqualTo(472);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie WHERE winner = FALSE", Integer.class))
                .isEqualTo(164);
        assertThat(jdbc.queryForList("""
                SELECT mp.producer FROM movie_producer mp JOIN movie m ON m.id = mp.movie_id
                WHERE m.title = 'Can''t Stop the Music'
                """, String.class)).containsExactly("Allan Carr");
        assertThat(jdbc.queryForObject("""
                SELECT studios FROM movie WHERE title = 'Can''t Stop the Music'
                """, String.class)).isEqualTo("Associated Film Distribution");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM movie_producer mp JOIN movie m ON m.id = mp.movie_id
                WHERE m.winner = TRUE
                """, Integer.class)).isEqualTo(98);
    }

    @Test
    void returnsExpectedIntervalsFromProvidedCsv() throws Exception {
        var response = http.getForEntity("/api/awards/intervals", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).startsWith("application/json");
        assertThat(mapper.readTree(response.getBody())).isEqualTo(mapper.readTree("""
                {
                  "min": [{"producer":"Joel Silver","interval":1,"previousWin":1990,"followingWin":1991}],
                  "max": [{"producer":"Matthew Vaughn","interval":13,"previousWin":2002,"followingWin":2015}]
                }
                """));
    }

    @Test
    void exposesAReadOnlyHttpResource() {
        assertThat(http.getForEntity("/api/awards/unknown", String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.exchange("/api/awards/intervals", HttpMethod.POST, HttpEntity.EMPTY, String.class)
                .getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }
    @Test
    void hidesDatasetManagementAndOpenApiByDefault() {
        assertThat(http.postForEntity("/api/movies/import", null, String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.postForEntity("/api/movies/reset", null, String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.getForEntity("/v3/api-docs", String.class).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
