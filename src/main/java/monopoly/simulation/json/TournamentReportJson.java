package monopoly.simulation.json;

import java.util.Locale;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import monopoly.model.board.Board;
import monopoly.simulation.TournamentConfig;
import monopoly.simulation.TournamentReport;

/** Форматирует статистику последовательного турнира в JSON. */
public final class TournamentReportJson {
    private TournamentReportJson() {
    }

    /**
     * Форматирует параметры, счётчики партий и статистику.
     * @param config настройки проведённого турнира
     * @param report итоговый результат турнира
     * @return текст JSON с полным рейтингом клеток
     */
    public static String format(TournamentConfig config, TournamentReport report) {
        Board board = Board.createClassic();
        String strategies = config.strategies().stream()
                .map(strategy -> quote(strategy.name()))
                .collect(Collectors.joining(", "));
        String results = config.strategies().stream()
                .map(strategy -> "    { \"strategy\": " + quote(strategy.name())
                        + ", \"wins\": " + report.winsByStrategy().get(strategy)
                        + ", \"winShare\": " + numberOrNull(report.winShare(strategy)) + " }")
                .collect(Collectors.joining(",\n"));
        String rent = report.rentRanking().stream()
                .map(cell -> "    { \"cellIndex\": " + cell.cellIndex()
                        + ", \"name\": " + quote(board.getCell(cell.cellIndex()).getName())
                        + ", \"rent\": " + cell.rent() + " }")
                .collect(Collectors.joining(",\n"));
        return String.format(Locale.ROOT, """
                {
                  "config": {
                    "games": %d,
                    "seed": %d,
                    "strategies": [%s],
                    "commandLimit": %d,
                    "workers": %d
                  },
                  "mode": "sequential",
                  "workersUsed": 1,
                  "completedGames": %d,
                  "incompleteGames": %d,
                  "averageTurns": %s,
                  "strategyResults": [
                %s
                  ],
                  "rentRanking": [
                %s
                  ]
                }
                """, config.games(), config.seed(), strategies, config.commandLimit(), config.workers(),
                report.completedGames(), report.incompleteGames(), numberOrNull(report.averageTurns()), results, rent);
    }

    private static String numberOrNull(OptionalDouble value) {
        return value.isPresent() ? Double.toString(value.getAsDouble()) : "null";
    }

    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '"' || character == '\\') {
                json.append('\\').append(character);
            } else if (character < 0x20) {
                json.append("\\u").append("00");
                json.append(Character.forDigit(character >>> 4, 16));
                json.append(Character.forDigit(character & 15, 16));
            } else {
                json.append(character);
            }
        }
        return json.append('"').toString();
    }
}
