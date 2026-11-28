package newbank.server;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

final class Transaction {
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final String command;
    private final LocalDate date;

    Transaction(String command, LocalDate date) {
        if (command == null || command.isBlank() || date == null) {
            throw new IllegalArgumentException("Invalid transaction data");
        }
        this.command = command;
        this.date = date;
    }

    String getCommand() {
        return command;
    }

    LocalDate getDate() {
        return date;
    }

    @Override
    public String toString() {
        return String.format("%-50s %s", command, date.format(DISPLAY_DATE));
    }
}
