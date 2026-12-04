package com.stockbrief;

import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.web.server.ResponseStatusException;

record DateRange(LocalDate from, LocalDate to) {
    DateRange {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "From date must precede or equal to date");
        }
        if (outsideSupportedYears(from) || outsideSupportedYears(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates must be between 1002 and 9998");
        }
    }

    MapSqlParameterSource parameters() {
        var parameters = new MapSqlParameterSource();
        if (from != null) {
            parameters.addValue("start", from.atStartOfDay());
        }
        if (to != null) {
            parameters.addValue("end", to.plusDays(1).atStartOfDay());
        }
        return parameters;
    }

    private static boolean outsideSupportedYears(LocalDate date) {
        return date != null && (date.getYear() < 1002 || date.getYear() > 9998);
    }
}
