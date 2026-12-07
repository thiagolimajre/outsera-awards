package com.outsera.challenge.awards.movie;

import java.io.IOException;

import com.outsera.challenge.awards.exception.InvalidCsvException;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Profile("test-data")
@RestController
@RequestMapping("/api/movies")
public class MovieImportController {

    private final MovieImportService service;

    public MovieImportController(MovieImportService service) {
        this.service = service;
    }

    @Operation(summary = "Substitui a massa atual por um CSV")
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MovieImportResponse importCsv(@RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new InvalidCsvException("O arquivo CSV está vazio");
        }
        try (var input = file.getInputStream()) {
            return service.importCsv(input);
        }
    }

    @Operation(summary = "Restaura o CSV original do classpath")
    @PostMapping("/reset")
    public MovieImportResponse reset() throws IOException {
        try (var input = new ClassPathResource("Movielist.csv").getInputStream()) {
            var result = service.importCsv(input);
            return new MovieImportResponse("Massa original restaurada", result.totalMovies(), result.totalWinners());
        }
    }
}
