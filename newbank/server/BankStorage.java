
package newbank.server;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


final class BankStorage {
    private static final int FILE_VERSION = 1;
    private BankStorage() { }

    // Save all customers and accounts to a JSON file.
    static void save(Path destination, Map<String, Customer> customers) throws IOException {
        String json = toJson(customers);
        Path absolute = destination.toAbsolutePath();
        Path directory = absolute.getParent();
        Path temporary = Files.createTempFile(directory, "NewBank_data-", ".tmp");

        try {
            Files.writeString(temporary, json, StandardCharsets.UTF_8);

            try {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally {
            Files.deleteIfExists(temporary);
        }
    }

    // Load customers and accounts from an existing JSON file.
    static Map<String, Customer> load(Path source) throws IOException {final Object parsed;
        try {
            parsed = new JsonParser(Files.readString(source, StandardCharsets.UTF_8)).parse();
        }
        catch (IllegalArgumentException e) {throw new IOException("Invalid JSON in " + source + ": " + e.getMessage(), e);
        }

        try {
            Map<String, Object> root = object(parsed, "root");
            BigDecimal version = number(root.get("version"), "version");

            if (version.compareTo(BigDecimal.valueOf(FILE_VERSION)) != 0) {
                throw new IllegalArgumentException("Unsupported data version: " + version);
            }

            Map<String, Customer> loaded = new HashMap<>();
            Set<String> usernames = new HashSet<>();
            Set<String> accountIds = new HashSet<>();
            Set<String> offerIds = new HashSet<>();

            for (Object entry : array(root.get("customers"), "customers")) {
                Map<String, Object> item = object(entry, "customer");
                String id = string(item.get("customerId"), "customerId");
                String username = string(item.get("username"), "username");
                String passwordHash = string(item.get("passwordHash"), "passwordHash");

                if (!usernames.add(username)) {
                    throw new IllegalArgumentException("Duplicate username: " + username);
                }
                Object activeLoanValue = item.get("activeLoanId");
                String activeLoanId = activeLoanValue == null ? null : string(activeLoanValue, "activeLoanId");
                Customer customer = new Customer(id, username, passwordHash, activeLoanId);

                Object activeLoanJson = item.get("activeLoan");
                if (activeLoanJson != null) {
                    Map<String, Object> loanData = object(activeLoanJson, "activeLoan");
                    String loanId = string(loanData.get("loanId"), "loanId");
                    String lenderId = string(loanData.get("lenderId"), "lenderId");
                    String accountId = string(loanData.get("incomingAccountId"), "incomingAccountId");
                    BigDecimal principal = new BigDecimal(string(loanData.get("principal"), "principal"));
                    BigDecimal percentage = new BigDecimal(string(loanData.get("percentage"), "percentage"));
                    BigDecimal totalRepay = new BigDecimal(string(loanData.get("totalRepay"), "totalRepay"));
                    LocalDate startDate = LocalDate.parse(string(loanData.get("date"), "date"));
                    Loan activeLoan = new Loan(
                        loanId, lenderId, id, accountId,
                        principal, percentage, totalRepay, startDate);
                    // Older files have no amountRepaid, so their loans start with nothing repaid.
                    if (loanData.containsKey("amountRepaid")) {
                        activeLoan.restoreAmountRepaid(new BigDecimal(string(loanData.get("amountRepaid"), "amountRepaid")));
                    }
                    customer.restoreActiveLoan(activeLoan);
                }

                Set<String> names = new HashSet<>();
                for (Object accountValue : array(item.get("accounts"), "accounts")) {
                    Map<String, Object> accountJson = object(accountValue, "account");
                    String accountId = string(accountJson.get("accountId"), "accountId");
                    String accountName = string(accountJson.get("accountName"), "accountName");
                    String type = string(accountJson.get("accountType"), "accountType");
                    String balanceText = string(accountJson.get("balance"), "balance");

                    if (!accountIds.add(accountId) || !names.add(accountName)) {
                        throw new IllegalArgumentException("Repeated account ID or name: " + accountName);
                    }

                    Account account = new Account(accountId, accountName, new BigDecimal(balanceText), Account.AccountType.valueOf(type));
                    customer.addAccount(account);
                }

                //Restore the reserved account BEFORE the default account checks and hides it
                Object reservedValue = item.get("reservedAccountId");
                if (reservedValue != null
                        && !customer.restoreReservedAccountId(string(reservedValue, "reservedAccountId"))) {
                    throw new IllegalArgumentException("Invalid reserved account for " + username);
                }

                // Older files use the first account until an explicit default is saved.
                if (item.containsKey("defaultReceivingAccountId")) {
                    Object defaultValue = item.get("defaultReceivingAccountId");
                    if (defaultValue == null) {
                        if (!customer.getAccounts().isEmpty()) {
                            throw new IllegalArgumentException("Missing default receiving account");
                        }
                    } else {
                        String defaultId = string(defaultValue, "defaultReceivingAccountId");
                        Account defaultAccount = null;
                        for (Account account : customer.getAccounts()) {
                            if (account.getAccountId().equals(defaultId)) {
                                defaultAccount = account;
                                break;
                            }
                        }
                        if (!customer.setDefaultReceivingAccount(defaultAccount)) {
                            throw new IllegalArgumentException("Invalid default receiving account");
                        }
                    }
                }

                // Older files have no history, so their customers start with an empty list.
                if (item.containsKey("transactions")) {
                    for (Object transactionValue : array(item.get("transactions"), "transactions")) {
                        Map<String, Object> transactionJson = object(transactionValue, "transaction");
                        String command = string(transactionJson.get("command"), "command");
                        LocalDate date = LocalDate.parse(string(transactionJson.get("date"), "date"));
                        customer.addTransaction(new Transaction(command, date));
                    }
                }

                // Older files have no loan offers, so their customers start with none.
                if (item.containsKey("loanOffers")) {
                    for (Object offerValue : array(item.get("loanOffers"), "loanOffers")) {
                        Map<String, Object> o = object(offerValue, "loanOffer");

                Loan offer = new Loan(
                        string(o.get("offerId"), "offerId"),
                        customer.getCustomerId(),
                        string(o.get("accountId"), "accountId"),
                        new BigDecimal(string(o.get("principal"), "principal")),
                        new BigDecimal(string(o.get("percentage"), "percentage")),
                        new BigDecimal(string(o.get("totalRepay"), "totalRepay")),
                        LocalDate.parse(string(o.get("date"), "date")));
                if (!offerIds.add(offer.getLoanId())) {
                    throw new IllegalArgumentException("Duplicate loan offer ID: " + offer.getLoanId());
                }
                customer.addLoanOffer(offer);
            }
        }
                //the reserved account must hold exactly the amount of the open offers principal
                if (!customer.reservedFundsOfferMatch()) {
                    throw new IllegalArgumentException("Reserved funds do not match loan offers for " + username);
                }

                if (loaded.putIfAbsent(customer.getCustomerId(), customer) != null) {
                    throw new IllegalArgumentException("Duplicate customer ID: " + id);
                }
            }

            return loaded;

        }
        catch (RuntimeException e) {
            throw new IOException("Invalid bank data in " + source + ": " + e.getMessage(), e);
        }
    }

    // Convert the bank's customer map into JSON text.
    private static String toJson(Map<String, Customer> customers) {
        StringBuilder out = new StringBuilder();
        out.append("{\n  \"version\": ").append(FILE_VERSION).append(",\n  \"customers\": [\n");
        boolean firstCustomer = true;

        for (Customer c : customers.values()) {
            if (!firstCustomer) {
                out.append(",\n");
            }
            firstCustomer = false;
            out.append("    {\n      \"customerId\": ");
            quoted(out, c.getCustomerId());
            out.append(",\n      \"username\": ");
            quoted(out, c.getUsername());
            out.append(",\n      \"passwordHash\": ");
            quoted(out, c.getPasswordHash());
            out.append(",\n      \"defaultReceivingAccountId\": ");
            if (c.getDefaultReceivingAccountId() == null) {
                out.append("null");
            } else {
                quoted(out, c.getDefaultReceivingAccountId());
            }
            out.append(",\n      \"activeLoanId\": ");
            if (c.getActiveLoanId() == null) {
                out.append("null");
            } else {
                quoted(out, c.getActiveLoanId());
            }
            // Saves the accepted loan terms
            out.append(",\n      \"activeLoan\": ");
            Loan activeLoan = c.getActiveLoan();
            if (activeLoan == null) {
                out.append("null");
            } else {
                out.append("{\"loanId\": ");
                quoted(out, activeLoan.getLoanId());
                out.append(", \"lenderId\": ");
                quoted(out, activeLoan.getLenderId());
                out.append(", \"borrowerId\": ");
                quoted(out, activeLoan.getBorrowerId());
                out.append(", \"incomingAccountId\": ");
                quoted(out, activeLoan.getIncomingAccountId());
                out.append(", \"principal\": ");
                quoted(out, activeLoan.getPrincipal().toPlainString());
                out.append(", \"percentage\": ");
                quoted(out, activeLoan.getPercentage().toPlainString());
                out.append(", \"totalRepay\": ");
                quoted(out, activeLoan.getTotalRepay().toPlainString());
                out.append(", \"amountRepaid\": ");
                quoted(out, activeLoan.getAmountRepaid().toPlainString());
                out.append(", \"date\": ");
                quoted(out, activeLoan.getStartDate().toString());
                out.append("}");
            }
            out.append(",\n      \"reservedAccountId\": ");
            if (c.getReservedAccountId() == null) {
                out.append("null");
            } else {
                quoted(out, c.getReservedAccountId());
            }
            out.append(",\n      \"accounts\": [\n");
            boolean firstAccount = true;

            for (Account a : c.getAllAccounts()) {
                if (!firstAccount) {
                    out.append(",\n");
                }
                firstAccount = false;
                out.append("        {\"accountId\": ");
                quoted(out, a.getAccountId());
                out.append(", \"accountName\": ");
                quoted(out, a.getAccountName());
                out.append(", \"accountType\": ");
                quoted(out, a.getAccountType().name());
                out.append(", \"balance\": ");
                quoted(out, a.getBalance().toPlainString());
                out.append("}");
            }
            out.append("\n      ],\n      \"transactions\": [");
            boolean firstTransaction = true;
            for (Transaction transaction : c.getTransactions()) {
                if (!firstTransaction) {
                    out.append(",");
                }
                firstTransaction = false;
                out.append("\n        {\"command\": ");
                quoted(out, transaction.getCommand());
                out.append(", \"date\": ");
                quoted(out, transaction.getDate().toString());
                out.append("}");
            }
            out.append("\n      ],\n    \"loanOffers\": [");
            boolean firstOffer = true;
            for(Loan offer : c.getLoanOffers()) {
                if (!firstOffer) {
                    out.append(",");
                }
                firstOffer = false;
                out.append("\n        {\"offerId\": ");
                quoted(out, offer.getLoanId());
                out.append(", \"accountId\": ");
                quoted(out, offer.getIncomingAccountId());
                out.append(", \"principal\": ");
                quoted(out, offer.getPrincipal().toPlainString());
                out.append(", \"percentage\": ");
                quoted(out, offer.getPercentage().toPlainString());
                out.append(", \"totalRepay\": ");
                quoted(out, offer.getTotalRepay().toPlainString());
                out.append(", \"date\": ");
                quoted(out, offer.getStartDate().toString());
                out.append("}");
            }
            out.append("\n      ]\n    }");
        }
        out.append("\n  ]\n}\n");
        return out.toString();
    }

    // Escape text correctly when writing JSON strings.
    private static void quoted(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\b':
                    out.append("\\b");
                    break;
                case '\f':
                    out.append("\\f");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (ch < 0x20) {
                        out.append(String.format("\\u%04x", (int) ch));
                    }
                    else {
                        out.append(ch);
                    }
            }
        }
        out.append('"');
    }

    // Check that a JSON value is an object.
    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object v, String field) {
        if (!(v instanceof Map)) {
            throw new IllegalArgumentException("Expected object: " + field);
        }
        return (Map<String, Object>) v;
    }

    // Check that a JSON value is an array.
    private static List<?> array(Object v, String field) {
        if (!(v instanceof List)) {
            throw new IllegalArgumentException("Expected array: " + field);
        }
        return (List<?>) v;
    }

    // Check that a JSON value is a non-empty string.
    private static String string(Object v, String field) {
        if (!(v instanceof String) || ((String) v).isBlank()) {
            throw new IllegalArgumentException("Expected non-empty string: " + field);
        }
        return (String) v;
    }

    // Check that a JSON value is a number.
    private static BigDecimal number(Object v, String field) {
        if (!(v instanceof BigDecimal)) {
            throw new IllegalArgumentException("Expected number: " + field);
        }
        return (BigDecimal) v;
    }

    // Built-in JSON parser implementation.
    private static final class JsonParser {
        private final String input;
        private int index;
        JsonParser(String input) {
            this.input = input;
        }
        Object parse() {
            Object value = value(0);
            whitespace();

            if (index != input.length()) {
                error("Unexpected trailing text");
            }
            return value;
        }

        private Object value(int depth) {
            if (depth > 48) {
                error("JSON nesting too deep");
            }

            whitespace();

            if (index >= input.length()) {
                error("Unexpected end of JSON");
            }
            char ch = input.charAt(index);
            if (ch == '{') {
                return object(depth + 1);
            }
            if (ch == '[') {
                return array(depth + 1);
            }
            if (ch == '"') {
                return string();
            }
            if (ch == 't') {
                literal("true");
                return Boolean.TRUE;
            }
            if (ch == 'f') {
                literal("false");
                return Boolean.FALSE;
            }
            if (ch == 'n') {
                literal("null");
                return null;
            }
            if (ch == '-' || (ch >= '0' && ch <= '9')) {
                return number();
            }
            error("Unexpected character");
            return null;
        }

        private Map<String, Object> object(int depth) {
            take('{');
            Map<String, Object> result = new LinkedHashMap<>();
            whitespace();
            if (next('}')) {
                return result;
            }
            do {
                whitespace();
                if (index >= input.length() || input.charAt(index) != '"') {
                    error("Expected quoted key");
                }

                String key = string();
                whitespace();
                take(':');
                Object val = value(depth);

                if (result.containsKey(key)) {
                    error("Duplicate JSON key");
                }
                result.put(key, val);
                whitespace();

                if (next('}')) {
                    return result;
                }
                take(',');
            } while (true);
        }

        private List<Object> array(int depth) {
            take('[');
            List<Object> result = new ArrayList<>();
            whitespace();

            if (next(']')) {
                return result;
            }
            do {
                result.add(value(depth));
                whitespace();

                if (next(']')) {
                    return result;
                }
                take(',');
            } while (true);
        }

        private String string() {
            take('"');
            StringBuilder result = new StringBuilder();
            while (index < input.length()) {
                char ch = input.charAt(index++);

                if (ch == '"') {
                    return result.toString();
                }
                if (ch < 0x20) {
                    error("Unescaped control character");
                }
                if (ch != '\\') {
                    result.append(ch);
                    continue;
                }
                if (index >= input.length()) {
                    error("Incomplete string escape");
                }

                char esc = input.charAt(index++);

                switch (esc) {
                    case '"':
                        result.append('"');
                        break;
                    case '\\':
                        result.append('\\');
                        break;
                    case '/':
                        result.append('/');
                        break;
                    case 'b':
                        result.append('\b');
                        break;
                    case 'f':
                        result.append('\f');
                        break;
                    case 'n':
                        result.append('\n');
                        break;
                    case 'r':
                        result.append('\r');
                        break;
                    case 't':
                        result.append('\t');
                        break;
                    case 'u':
                        if (index + 4 > input.length()) {
                            error("Incomplete Unicode escape");
                        }

                        try {
                            result.append((char) Integer.parseInt(input.substring(index, index + 4), 16));
                        }
                        catch (NumberFormatException e) {
                            error("Bad Unicode escape");
                        }

                        index += 4;
                        break;
                    default:
                        error("Invalid string escape");
                }
            }
            error("Unterminated string");
            return "";
        }

        private BigDecimal number() {
            int start = index;
            next('-');

            if (next('0')) {
                // Leading zeroes are rejected by later parsing.
            }
            else {
                digits(true);
            }

            if (next('.')) {
                digits(true);
            }

            if (next('e') || next('E')) {
                if (!next('+')) {
                    next('-');
                }
                digits(true);
            }

            try {
                return new BigDecimal(input.substring(start, index));
            }
            catch (NumberFormatException e) {
                error("Invalid number");
                return BigDecimal.ZERO;
            }
        }

        private void digits(boolean atLeastOne) {
            int start = index;

            while (index < input.length() && input.charAt(index) >= '0' && input.charAt(index) <= '9') {
                index++;
            }

            if (atLeastOne && index == start) {
                error("Expected digit");
            }
        }

        private void literal(String expected) {
            if (!input.startsWith(expected, index)) {
                error("Invalid literal");
            }
            index += expected.length();
        }

        private void whitespace() {
            while (index < input.length()) {
                char ch = input.charAt(index);

                if (ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t') {
                    index++;
                }
                else {
                    break;
                }
            }
        }

        private boolean next(char expected) {
            if (index < input.length() && input.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void take(char expected) {
            whitespace();

            if (!next(expected)) {
                error("Expected '" + expected + "'");
            }
        }

        private void error(String message) {
            throw new IllegalArgumentException(message + " at position " + index);
        }
    }
}
