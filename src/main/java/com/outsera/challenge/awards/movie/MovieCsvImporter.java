package com.outsera.challenge.awards.movie;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class MovieCsvImporter implements ApplicationRunner {

    private final MovieImportService service;
    private final Resource source;

    public MovieCsvImporter(MovieImportService service, @Value("${app.movies.csv}") Resource source) {
        this.service = service;
        this.source = source;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (var input = source.getInputStream()) {
            service.importCsv(input);
        }
    }
}
