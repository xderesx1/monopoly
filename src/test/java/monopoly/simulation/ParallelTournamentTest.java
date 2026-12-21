package monopoly.simulation;

import java.util.List;
import java.util.stream.IntStream;
import monopoly.bot.PurchaseStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.*;

class ParallelTournamentTest {
    @Test
    @Timeout(20)
    void shouldPreserveTheOrderAndResultsOfCompletedAndLimitedGames() {
        TournamentRunner runner = new TournamentRunner();
        List<PurchaseStrategy> strategies = List.of(PurchaseStrategy.CAUTIOUS, PurchaseStrategy.AGGRESSIVE);
        TournamentRun sequential = runner.runDetailed(new TournamentConfig(12, 7026L, strategies, 900, 1));
        TournamentRun parallel = runner.runDetailed(new TournamentConfig(12, 7026L, strategies, 900, 4));

        assertEquals(1, sequential.workersUsed());
        assertEquals(4, parallel.workersUsed());
        assertTrue(parallel.report().completedGames() > 0);
        assertTrue(parallel.report().incompleteGames() > 0);
        assertEquals(sequential.report(), parallel.report());
        assertEquals(sequential.games(), parallel.games());
        assertEquals(IntStream.rangeClosed(1, 12).boxed().toList(),
                parallel.games().stream().map(TournamentRun.GameResult::number).toList());
        for (int i = 0; i < parallel.games().size(); i++) {
            TournamentRun.GameResult game = parallel.games().get(i);
            assertEquals(7026L + i, game.seed());
            assertEquals(strategies.get(i % 2), game.firstStrategy());
        }
    }

    @Test
    void shouldUseOneWorkerForOneGameEvenWhenMoreAreRequested() {
        TournamentRun run = new TournamentRunner().runDetailed(new TournamentConfig(1, 7026L,
                List.of(PurchaseStrategy.CAUTIOUS, PurchaseStrategy.AGGRESSIVE), 1, 4));

        assertEquals(1, run.workersUsed());
        assertEquals(1, run.games().size());
        assertEquals(1, run.games().get(0).commands());
        assertTrue(run.games().get(0).winner().isEmpty());
    }

    @Test
    void shouldPreserveInterruptStatusWhenParallelTournamentIsCancelled() {
        TournamentConfig config = new TournamentConfig(3, 7026L,
                List.of(PurchaseStrategy.CAUTIOUS, PurchaseStrategy.AGGRESSIVE), 1, 2);
        Thread.currentThread().interrupt();
        try {
            assertThrows(IllegalStateException.class, () -> new TournamentRunner().runDetailed(config));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
