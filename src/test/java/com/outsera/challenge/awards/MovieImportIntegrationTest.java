package com.outsera.challenge.awards;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test-data")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:import_tests")
class MovieImportIntegrationTest {

    private static final String IMPORT = "/api/movies/import";
    private static final String RESET = "/api/movies/reset";
    private static final String INTERVALS = "/api/awards/intervals";
    private static final String HEADER = "year;title;studios;producers;winner\n";
    private static final String ALTERNATIVE = HEADER + """
            2010;Filme C;Studio A;Carlos;yes
            2000;Filme A;Studio A;Carlos;yes
            2001;Filme B;Studio A;Carlos;yes
            2000;Filme D;Studio B;Roberto;yes
            2020;Filme E;Studio B;Roberto;yes
            2015;Filme F;Studio C;Marcos;yes
            2016;Filme G;Studio C;Marcos;yes
            2017;Filme H;Studio C;Marcos;
            """;
    private static final String OTHER = HEADER + """
            2000;A;S;Lia;yes
            2004;B;S;Lia;yes
            """;
    private static final String ORIGINAL_RESULT = """
            {"min":[{"producer":"Joel Silver","interval":1,"previousWin":1990,"followingWin":1991}],
             "max":[{"producer":"Matthew Vaughn","interval":13,"previousWin":2002,"followingWin":2015}]}
            """;
    private static final String ALTERNATIVE_RESULT = """
            {"min":[{"producer":"Carlos","interval":1,"previousWin":2000,"followingWin":2001},
                     {"producer":"Marcos","interval":1,"previousWin":2015,"followingWin":2016}],
             "max":[{"producer":"Roberto","interval":20,"previousWin":2000,"followingWin":2020}]}
            """;

    @Autowired private TestRestTemplate http;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void restoreFixture() {
        assertThat(http.postForEntity(RESET, null, String.class).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void importsValidCsvAndReportsCounts() throws Exception {
        var response = upload(ALTERNATIVE);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mapper.readTree(response.getBody())).isEqualTo(mapper.readTree("""
                {"message":"Importação realizada com sucesso","totalMovies":8,"totalWinners":7}
                """));
        assertThat(countMovies()).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie_producer", Integer.class)).isEqualTo(8);
    }

    @Test
    void calculatesIntervalsFromUploadedCsv() throws Exception {
        assertThat(upload(ALTERNATIVE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertIntervals(ALTERNATIVE_RESULT);
    }

    @Test
    void rejectsEmptyFile() throws Exception {
        assertBadRequest(upload(""));
        assertIntervals(ORIGINAL_RESULT);
    }

    @Test
    void rejectsInvalidHeader() throws Exception {
        assertBadRequest(upload("year;title;studios;producer;winner\n2000;A;S;Lia;yes\n"));
        assertIntervals(ORIGINAL_RESULT);
    }

    @Test
    void rejectsInvalidYear() throws Exception {
        assertBadRequest(upload(HEADER + "invalid;A;S;Lia;yes\n"));
        assertIntervals(ORIGINAL_RESULT);
    }

    @Test
    void rollsBackDeletionAndPartialInsertOnInvalidRow() throws Exception {
        assertThat(upload(ALTERNATIVE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertBadRequest(upload(OTHER + "invalid;C;S;Lia;yes\n"));
        assertThat(countMovies()).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM movie_producer", Integer.class)).isEqualTo(8);
        assertIntervals(ALTERNATIVE_RESULT);
    }

    @Test
    void restoresOriginalDataset() throws Exception {
        assertThat(upload(ALTERNATIVE).getStatusCode()).isEqualTo(HttpStatus.OK);
        var response = http.postForEntity(RESET, null, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mapper.readTree(response.getBody())).isEqualTo(mapper.readTree("""
                {"message":"Massa original restaurada","totalMovies":206,"totalWinners":42}
                """));
        assertThat(countMovies()).isEqualTo(206);
        assertIntervals(ORIGINAL_RESULT);
    }

    @Test
    void repeatedUploadReplacesInsteadOfAppending() throws Exception {
        assertThat(upload(ALTERNATIVE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(upload(ALTERNATIVE).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(countMovies()).isEqualTo(8);
        assertIntervals(ALTERNATIVE_RESULT);
    }

    @Test
    void concurrentUploadsDoNotMixDatasets() throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                ready.countDown();
                start.await();
                return upload(ALTERNATIVE);
            });
            var second = executor.submit(() -> {
                ready.countDown();
                start.await();
                return upload(OTHER);
            });
            boolean bothReady = ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            assertThat(bothReady).isTrue();
            assertThat(first.get(15, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(second.get(15, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);
        }
        if (countMovies() == 8) {
            assertIntervals(ALTERNATIVE_RESULT);
        } else {
            assertThat(countMovies()).isEqualTo(2);
            assertIntervals("""
                    {"min":[{"producer":"Lia","interval":4,"previousWin":2000,"followingWin":2004}],
                     "max":[{"producer":"Lia","interval":4,"previousWin":2000,"followingWin":2004}]}
                    """);
        }
    }

    @Test
    void documentsAllRoutesInOpenApi() throws Exception {
        var response = http.getForEntity("/v3/api-docs", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        var paths = mapper.readTree(response.getBody()).path("paths");
        assertThat(paths.path(INTERVALS).has("get")).isTrue();
        assertThat(paths.path(RESET).has("post")).isTrue();
        assertThat(paths.path(IMPORT).path("post").path("requestBody").path("content")
                .has("multipart/form-data")).isTrue();
    }

    @Test
    void rejectsMalformedQuotedCsvAndKeepsPreviousData() throws Exception {
        assertBadRequest(upload(HEADER + "2000;\"unterminated;S;Lia;yes\n"));
        assertIntervals(ORIGINAL_RESULT);
    }

    @Test
    void rejectsMissingFileAndUnsupportedContentType() {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("other", "not a file");
        assertThat(http.postForEntity(IMPORT, new HttpEntity<>(form, headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        assertThat(http.postForEntity(IMPORT, new HttpEntity<>("{}", headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    private ResponseEntity<String> upload(String csv) {
        var file = new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)) {
            @Override public String getFilename() { return "movies.csv"; }
        };
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("file", file);
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity(IMPORT, new HttpEntity<>(form, headers), String.class);
    }

    private void assertBadRequest(ResponseEntity<String> response) throws Exception {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
        assertThat(mapper.readTree(response.getBody()).path("status").asInt()).isEqualTo(400);
    }

    private void assertIntervals(String expected) throws Exception {
        var response = http.getForEntity(INTERVALS, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mapper.readTree(response.getBody())).isEqualTo(mapper.readTree(expected));
    }

    private int countMovies() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM movie", Integer.class);
    }
}
