package monopoly.ui;

import java.util.List;
import java.util.Map;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.turn.EndTurnCommand;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.simulation.SimulationResult;
import monopoly.simulation.SimulationRunner;

/** Консольная демонстрация одной партии между двумя стратегиями. */
public final class ConsoleSimulation {
    private static final long DEFAULT_SEED = 7026L;
    private static final int COMMAND_LIMIT = 50_000;

    /**
     * Проводит одну партию и печатает её результат.
     * @param seedArgument число типа long либо null для стандартного seed
     */
    public void run(String seedArgument) {
        long seed;
        try {
            seed = seedArgument == null ? DEFAULT_SEED : Long.parseLong(seedArgument);
        } catch (NumberFormatException exception) {
            System.out.println("Seed должен быть целым числом типа long.");
            return;
        }

        List<Player> players = List.of(new Player("p1", "Осторожный"), new Player("p2", "Агрессивный"));
        SimulationResult result = new SimulationRunner().run(players,
                Map.of("p1", PurchaseStrategy.CAUTIOUS, "p2", PurchaseStrategy.AGGRESSIVE), seed, COMMAND_LIMIT);
        long endedTurns = result.decisions().stream().filter(decision -> decision.command() instanceof EndTurnCommand).count();
        long auctions = result.events().stream().filter(GameEvent.AuctionFinished.class::isInstance).count();
        System.out.println("Seed: " + seed);
        System.out.println("Команд: " + result.decisions().size());
        System.out.println("Ходов, завершённых командой: " + endedTurns);
        System.out.println("Событий: " + result.events().size());
        System.out.println("Завершённых аукционов: " + auctions);
        System.out.println(result.winner()
                .map(player -> "Победитель: " + player.getName() + " (" + player.getId() + "), баланс: " + player.getBalance())
                .orElse("Партия не завершилась до лимита команд."));
    }
}
