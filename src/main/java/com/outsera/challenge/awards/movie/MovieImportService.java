package com.outsera.challenge.awards.movie;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.UncheckedIOException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.outsera.challenge.awards.exception.InvalidCsvException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.csv.DuplicateHeaderMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Service
public class MovieImportService {

    private static final Logger log = LoggerFactory.getLogger(MovieImportService.class);
    private static final Set<String> HEADERS = Set.of("year", "title", "studios", "producers", "winner");
    private static final Pattern PRODUCER_SEPARATOR = Pattern.compile("\\s*,\\s*(?:and\\s+)?|\\s+and\\s+",
            Pattern.CASE_INSENSITIVE);
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
            .setDelimiter(';')
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW)
            .get();

    private final MovieRepository repository;
    private final TransactionTemplate transaction;

    public MovieImportService(MovieRepository repository, PlatformTransactionManager manager) {
        this.repository = repository;
        this.transaction = new TransactionTemplate(manager);
    }

    // O lock cobre também o commit/rollback, e não apenas o corpo da transação.
    public synchronized MovieImportResponse importCsv(InputStream input) {
        MovieImportResponse result = transaction.execute(status -> {
            repository.deleteAll();
            processCsv(input);
            return new MovieImportResponse("Importação realizada com sucesso",
                    repository.countMovies(), repository.countWinners());
        });
        log.info("Importação concluída: {} filmes", result.totalMovies());
        return result;
    }

    private void processCsv(InputStream input) {
        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (var reader = new PushbackReader(new InputStreamReader(input, decoder), 1)) {
            int first = reader.read();
            if (first != -1 && first != '\uFEFF') {
                reader.unread(first);
            }
            try (var parser = FORMAT.parse(reader)) {
                if (!parser.getHeaderMap().keySet().equals(HEADERS)) {
                    throw new InvalidCsvException("Cabeçalho inválido: esperado year;title;studios;producers;winner");
                }
                for (CSVRecord row : parser) {
                    importRow(row);
                }
            }
        } catch (IOException | UncheckedIOException e) {
            throw new InvalidCsvException("Não foi possível ler o CSV. Verifique o formato e a codificação UTF-8.", e);
        } catch (IllegalArgumentException e) {
            throw new InvalidCsvException("Cabeçalho ou estrutura CSV inválida: " + e.getMessage(), e);
        }
    }

    private void importRow(CSVRecord row) {
        try {
            if (!row.isConsistent()) {
                throw new IllegalArgumentException("Quantidade de colunas inválida");
            }
            int year = Integer.parseInt(row.get("year").strip());
            String title = row.get("title").strip();
            List<String> producers = Arrays.stream(PRODUCER_SEPARATOR.split(row.get("producers")))
                    .map(String::strip)
                    .filter(name -> !name.isEmpty())
                    .distinct()
                    .toList();
            if (year <= 0 || title.isEmpty() || producers.isEmpty()) {
                throw new IllegalArgumentException("Ano, título e produtores são obrigatórios");
            }
            repository.insert(year, title, row.get("studios").strip(), parseWinner(row.get("winner")), producers);
        } catch (IllegalArgumentException e) {
            throw new InvalidCsvException("Registro CSV " + row.getRecordNumber() + ": " + e.getMessage(), e);
        }
    }

    private boolean parseWinner(String value) {
        String flag = value.strip();
        if ("yes".equalsIgnoreCase(flag)) {
            return true;
        }
        if (flag.isEmpty() || "no".equalsIgnoreCase(flag)) {
            return false;
        }
        throw new IllegalArgumentException("Valor de winner inválido: " + value);
    }
}
