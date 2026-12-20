package monopoly.ui;

import java.util.Locale;
import monopoly.bot.PurchaseStrategy;
import monopoly.model.board.Board;
import monopoly.simulation.TournamentReport;
import monopoly.simulation.TournamentRunner;

/** Показывает отчёт последовательного турнира. */
public final class ConsoleTournament {
    private static final long DEFAULT_SEED = 7026L;
    private static final int GAME_COUNT = 1000;
    private static final int COMMAND_LIMIT = 50_000;
    private static final int TOP_CELLS = 5;

    /**
     * Запускает турнир на тысячу партий и печатает статистику.
     * @param seedArgument число типа long либо null для стандартного начального seed
     */
    public void run(String seedArgument) {
        long seed;
        try {
            seed = seedArgument == null ? DEFAULT_SEED : Long.parseLong(seedArgument);
        } catch (NumberFormatException exception) {
            System.out.println("Seed должен быть целым числом типа long.");
            return;
        }

        TournamentReport report = new TournamentRunner().run(GAME_COUNT, seed, COMMAND_LIMIT);
        System.out.println("Начальный seed: " + seed);
        System.out.printf("Партий: %d, завершено: %d, остановлено по лимиту: %d%n",
                report.games(), report.completedGames(), report.incompleteGames());
        if (report.averageTurns().isPresent()) {
            System.out.printf(Locale.ROOT, "Средняя длительность: %.2f хода%n", report.averageTurns().getAsDouble());
        } else {
            System.out.println("Средняя длительность: нет завершённых партий");
        }
        for (PurchaseStrategy strategy : PurchaseStrategy.values()) {
            String share = report.winShare(strategy).isPresent()
                    ? String.format(Locale.ROOT, "%.2f%%", report.winShare(strategy).getAsDouble() * 100)
                    : "нет данных";
            System.out.printf("%s: %d побед, доля — %s%n", strategy, report.winsByStrategy().get(strategy), share);
        }
        System.out.println("Клетки с наибольшей суммой выплаченной аренды:");
        Board board = Board.createClassic();
        report.rentRanking().stream().limit(TOP_CELLS).forEach(income -> System.out.printf("[%d] %s — %d%n",
                income.cellIndex(), board.getCell(income.cellIndex()).getName(), income.rent()));
    }
}
