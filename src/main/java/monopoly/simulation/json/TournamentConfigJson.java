package monopoly.simulation.json;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import monopoly.bot.PurchaseStrategy;
import monopoly.simulation.TournamentConfig;

/** Читает JSON по фиксированной схеме настройки турнира. */
public final class TournamentConfigJson {
    private static final Set<String> FIELDS = Set.of("games", "seed", "strategies", "commandLimit", "workers");

    private TournamentConfigJson() {
    }

    /**
     * Разбирает один объект JSON; порядок полей произвольный.
     * @param json текст конфигурации
     * @return проверенные настройки турнира
     * @throws IllegalArgumentException при ошибке формата или недопустимом значении
     */
    public static TournamentConfig parse(String json) {
        Reader reader = new Reader(Objects.requireNonNull(json));
        Set<String> seen = new HashSet<>();
        int games = 0;
        long seed = 0;
        List<PurchaseStrategy> strategies = List.of();
        int commandLimit = 0;
        int workers = 0;

        reader.expect('{');
        if (!reader.consume('}')) {
            do {
                String name = reader.string();
                if (!seen.add(name)) {
                    throw reader.error("Поле повторяется: " + name);
                }
                reader.expect(':');
                switch (name) {
                    case "games" -> games = reader.integer(name);
                    case "seed" -> seed = reader.longInteger(name);
                    case "strategies" -> strategies = readStrategies(reader);
                    case "commandLimit" -> commandLimit = reader.integer(name);
                    case "workers" -> workers = reader.integer(name);
                    default -> throw reader.error("Неизвестное поле: " + name);
                }
            } while (reader.consume(','));
            reader.expect('}');
        }
        reader.expectEnd();
        List<String> missing = FIELDS.stream().filter(field -> !seen.contains(field)).sorted().toList();
        if (!missing.isEmpty()) {
            throw reader.error("Пропущены поля: " + String.join(", ", missing));
        }
        return new TournamentConfig(games, seed, strategies, commandLimit, workers);
    }

    private static List<PurchaseStrategy> readStrategies(Reader reader) {
        List<PurchaseStrategy> strategies = new ArrayList<>();
        reader.expect('[');
        if (!reader.consume(']')) {
            do {
                String name = reader.string();
                try {
                    strategies.add(PurchaseStrategy.valueOf(name));
                } catch (IllegalArgumentException exception) {
                    throw reader.error("Неизвестная стратегия: " + name);
                }
            } while (reader.consume(','));
            reader.expect(']');
        }
        return strategies;
    }

    private static final class Reader {
        private static final Pattern INTEGER = Pattern.compile("-?(?:0|[1-9][0-9]*)");
        private static final Pattern HEX = Pattern.compile("[0-9a-fA-F]{4}");
        private final String json;
        private int index;

        private Reader(String json) {
            this.json = json;
        }

        private boolean consume(char expected) {
            skipWhitespace();
            if (index < json.length() && json.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw error("Ожидался символ " + expected);
            }
        }

        private void expectEnd() {
            skipWhitespace();
            if (index != json.length()) {
                throw error("Лишние данные после объекта");
            }
        }

        private String string() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (index < json.length()) {
                char character = json.charAt(index++);
                if (character == '"') {
                    return result.toString();
                }
                if (character < 0x20) {
                    throw error("Управляющий символ внутри строки");
                }
                result.append(character == '\\' ? escapedCharacter() : character);
            }
            throw error("Незакрытая строка");
        }

        private char escapedCharacter() {
            if (index == json.length()) {
                throw error("Незавершённое экранирование");
            }
            char escape = json.charAt(index++);
            return switch (escape) {
                case '"', '\\', '/' -> escape;
                case 'b' -> '\b';
                case 'f' -> '\f';
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case 'u' -> unicodeCharacter();
                default -> throw error("Недопустимое экранирование");
            };
        }

        private char unicodeCharacter() {
            Matcher matcher = HEX.matcher(json).region(index, json.length());
            if (!matcher.lookingAt()) {
                throw error("Ожидались четыре шестнадцатеричные цифры");
            }
            index = matcher.end();
            return (char) Integer.parseInt(matcher.group(), 16);
        }

        private int integer(String field) {
            long value = longInteger(field);
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                throw error("Поле " + field + " выходит за диапазон int");
            }
            return (int) value;
        }

        private long longInteger(String field) {
            skipWhitespace();
            Matcher matcher = INTEGER.matcher(json).region(index, json.length());
            if (!matcher.lookingAt()) {
                throw error("Поле " + field + " должно быть целым числом");
            }
            index = matcher.end();
            try {
                return Long.parseLong(matcher.group());
            } catch (NumberFormatException exception) {
                throw error("Поле " + field + " выходит за диапазон long");
            }
        }

        private void skipWhitespace() {
            while (index < json.length() && " \t\r\n".indexOf(json.charAt(index)) >= 0) {
                index++;
            }
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(message + " (позиция " + (index + 1) + ")");
        }
    }
}
