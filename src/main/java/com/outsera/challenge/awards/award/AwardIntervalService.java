package com.outsera.challenge.awards.award;

import java.util.ArrayList;
import java.util.List;

import com.outsera.challenge.awards.movie.MovieRepository;
import com.outsera.challenge.awards.movie.WinningCredit;
import org.springframework.stereotype.Service;

@Service
public class AwardIntervalService {

    private final MovieRepository repository;

    public AwardIntervalService(MovieRepository repository) {
        this.repository = repository;
    }

    public AwardIntervalsResponse calculate() {
        List<AwardInterval> min = new ArrayList<>();
        List<AwardInterval> max = new ArrayList<>();
        WinningCredit previous = null;
        int shortest = Integer.MAX_VALUE;
        int longest = -1;

        // O repositório devolve as vitórias ordenadas por produtor e ano.
        for (WinningCredit current : repository.findWinningCredits()) {
            if (previous != null && previous.producer().equals(current.producer())) {
                int gap = current.year() - previous.year();
                var interval = new AwardInterval(current.producer(), gap, previous.year(), current.year());

                if (gap < shortest) {
                    shortest = gap;
                    min.clear();
                }
                if (gap == shortest) {
                    min.add(interval);
                }

                if (gap > longest) {
                    longest = gap;
                    max.clear();
                }
                if (gap == longest) {
                    max.add(interval);
                }
            }
            previous = current;
        }
        return new AwardIntervalsResponse(List.copyOf(min), List.copyOf(max));
    }
}
