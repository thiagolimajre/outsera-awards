package com.outsera.challenge.awards;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlternativeDatasetIntegrationTest {

    private static final String HEADER = "year;title;studios;producers;winner\n";
    private static final String EMPTY_RESULT = "{\"min\":[],\"max\":[]}";

    @TempDir
    Path directory;

    @Test
    void handlesUnsortedInputMultipleProducersConsecutiveWinsAndTies() throws Exception {
        Path csv = writeCsv(HEADER + """
                2010;A3;Studio;Ana;yes
                2017;B3;Studio;Bruno;yes
                2001;A2;Studio;Ana;yes
                2000;"A; B";"Studio, Other";Ana, Carla and Diego;yes
                2016;B2;Studio;Bruno;yes
                2007;B1;Studio;Bruno;yes
                2009;C2;Studio;Carla;yes
                2001;D2;Studio;Diego;yes
                2000;Nominated;Studio;Bruno;
                2006;Nominated again;Studio;Ana;no
                """);
        try (var context = start(csv)) {
            assertResponse(context, """
                    {
                      "min": [
                        {"producer":"Ana","interval":1,"previousWin":2000,"followingWin":2001},
                        {"producer":"Bruno","interval":1,"previousWin":2016,"followingWin":2017},
                        {"producer":"Diego","interval":1,"previousWin":2000,"followingWin":2001}
                      ],
                      "max": [
                        {"producer":"Ana","interval":9,"previousWin":2001,"followingWin":2010},
                        {"producer":"Bruno","interval":9,"previousWin":2007,"followingWin":2016},
                        {"producer":"Carla","interval":9,"previousWin":2000,"followingWin":2009}
                      ]
                    }
                    """);
            var jdbc = context.getBean(JdbcTemplate.class);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie", Integer.class)).isEqualTo(10);
            assertThat(jdbc.queryForList("""
                    SELECT mp.producer FROM movie_producer mp JOIN movie m ON m.id = mp.movie_id
                    WHERE m.title = 'A; B' ORDER BY mp.producer
                    """, String.class)).containsExactly("Ana", "Carla", "Diego");
        }
    }

    @Test
    void countsDifferentWinningMoviesInSameYearWithoutDuplicatingCreditsWithinMovie() throws Exception {
        Path csv = writeCsv("\uFEFF" + HEADER + """
                2021;Film C;Studio;Alex;YES
                2020;Film A;Studio;Alex, Alex, and Béa;yes
                2020;Film B;Studio;Alex;yes
                """);
        try (var context = start(csv)) {
            assertResponse(context, """
                    {
                      "min": [{"producer":"Alex","interval":0,"previousWin":2020,"followingWin":2020}],
                      "max": [{"producer":"Alex","interval":1,"previousWin":2020,"followingWin":2021}]
                    }
                    """);
            assertThat(context.getBean(JdbcTemplate.class)
                    .queryForList("SELECT producer FROM movie_producer ORDER BY producer", String.class))
                    .containsExactlyInAnyOrder("Alex", "Alex", "Alex", "Béa");
        }
    }

    @Test
    void returnsSamePairInBothArraysWhenOnlyOneIntervalExists() throws Exception {
        Path csv = writeCsv(HEADER + """
                2010;Film A;Studio;Alex;yes
                2015;Film B;Studio;Alex;yes
                """);
        try (var context = start(csv)) {
            assertResponse(context, """
                    {
                      "min": [{"producer":"Alex","interval":5,"previousWin":2010,"followingWin":2015}],
                      "max": [{"producer":"Alex","interval":5,"previousWin":2010,"followingWin":2015}]
                    }
                    """);
        }
    }

    @Test
    void returnsAllTiedPairsEvenWhenTheyBelongToSameProducer() throws Exception {
        Path csv = writeCsv(HEADER + """
                2000;Film A;Studio;Alex;yes
                2002;Film B;Studio;Alex;yes
                2004;Film C;Studio;Alex;yes
                """);
        try (var context = start(csv)) {
            assertResponse(context, """
                    {
                      "min": [
                        {"producer":"Alex","interval":2,"previousWin":2000,"followingWin":2002},
                        {"producer":"Alex","interval":2,"previousWin":2002,"followingWin":2004}
                      ],
                      "max": [
                        {"producer":"Alex","interval":2,"previousWin":2000,"followingWin":2002},
                        {"producer":"Alex","interval":2,"previousWin":2002,"followingWin":2004}
                      ]
                    }
                    """);
        }
    }

    @Test
    void returnsEmptyArraysWhenNoProducerHasTwoWins() throws Exception {
        Path csv = writeCsv(HEADER + """
                2000;Film A;Studio;Alex;yes
                2001;Film B;Studio;Béa;yes
                2002;Film C;Studio;Alex;
                """);
        try (var context = start(csv)) {
            assertResponse(context, EMPTY_RESULT);
        }
    }

    @Test
    void returnsEmptyArraysForHeaderOnlyCsv() throws Exception {
        try (var context = start(writeCsv(HEADER))) {
            assertResponse(context, EMPTY_RESULT);
        }
    }

    @Test
    void rejectsInvalidDataDuringStartup() throws Exception {
        Path csv = writeCsv(HEADER + """
                2000;Film A;Studio;Alex;yes
                invalid;Film B;Studio;Béa;yes
                """);
        assertThatThrownBy(() -> { try (var context = start(csv)) { /* startup must fail */ } })
                .hasStackTraceContaining("Registro CSV");
    }

    @Test
    void rejectsUnexpectedHeadersDuringStartup() throws Exception {
        Path csv = writeCsv("year;title;studios;producer;winner\n2000;A;Studio;Alex;yes\n");
        assertThatThrownBy(() -> { try (var context = start(csv)) { /* startup must fail */ } })
                .hasStackTraceContaining("Cabeçalho inválido");
    }

    private Path writeCsv(String content) throws Exception {
        return Files.writeString(directory.resolve("movies.csv"), content);
    }

    private ConfigurableApplicationContext start(Path csv) {
        return new SpringApplicationBuilder(AwardsApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:test_" + UUID.randomUUID(),
                "--app.movies.csv=" + csv.toUri(),
                "--spring.main.banner-mode=off");
    }

    private void assertResponse(ConfigurableApplicationContext context, String expected) throws Exception {
        int port = ((ServletWebServerApplicationContext) context).getWebServer().getPort();
        var http = new TestRestTemplate();
        var response = http.getForEntity("http://localhost:" + port + "/api/awards/intervals", String.class);
        var mapper = context.getBean(ObjectMapper.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mapper.readTree(response.getBody())).isEqualTo(mapper.readTree(expected));
    }
}
