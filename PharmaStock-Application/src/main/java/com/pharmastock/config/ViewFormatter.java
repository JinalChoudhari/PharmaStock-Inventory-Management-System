package com.pharmastock.config;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Thymeleaf helper bean, used as ${@fmt.money(x)}. */
@Component("fmt")
public class ViewFormatter {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);

    public String money(BigDecimal v) {
        BigDecimal value = v == null ? BigDecimal.ZERO : v.setScale(2, RoundingMode.HALF_UP);
        return "\u20B9" + new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(value);
    }

    public String number(BigDecimal v) {
        BigDecimal value = v == null ? BigDecimal.ZERO : v.setScale(2, RoundingMode.HALF_UP);
        return new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(value);
    }

    public String date(LocalDate d) {
        return d == null ? "-" : d.format(DATE);
    }

    public String dateTime(LocalDateTime d) {
        return d == null ? "-" : d.format(DATETIME);
    }
}
