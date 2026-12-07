package com.outsera.challenge.awards.award;

import java.util.List;

public record AwardIntervalsResponse(List<AwardInterval> min, List<AwardInterval> max) {
}
