package monopoly.simulation;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import monopoly.bot.PurchaseStrategy;
import monopoly.simulation.TournamentRun.GameResult;
import org.junit.jupiter.api.Test;

import static monopoly.bot.PurchaseStrategy.AGGRESSIVE;
import static monopoly.bot.PurchaseStrategy.CAUTIOUS;
import static org.junit.jupiter.api.Assertions.*;

class TournamentReportTest {
    @Test
    void shouldAggregateOnlyCompletedGamesAndRankPaidRent() {
        TournamentReport report = TournamentReport.aggregate(List.of(
                game(Optional.of(CAUTIOUS), 10, Map.of(1, 50L, 3, 80L)),
                game(Optional.of(AGGRESSIVE), 20, Map.of(1, 30L, 6, 90L)),
                game(Optional.of(AGGRESSIVE), 30, Map.of(6, 10L)),
                game(Optional.empty(), 1000, Map.of(39, 1000L))));

        assertEquals(4, report.games());
        assertEquals(3, report.completedGames());
        assertEquals(1, report.incompleteGames());
        assertEquals(20.0, report.averageTurns().orElseThrow(), 0.0001);
        assertEquals(Map.of(CAUTIOUS, 1L, AGGRESSIVE, 2L), report.winsByStrategy());
        assertEquals(1.0 / 3, report.winShare(CAUTIOUS).orElseThrow(), 0.0001);
        assertEquals(2.0 / 3, report.winShare(AGGRESSIVE).orElseThrow(), 0.0001);
        assertEquals(List.of(new TournamentReport.CellIncome(6, 100),
                new TournamentReport.CellIncome(1, 80), new TournamentReport.CellIncome(3, 80)), report.rentRanking());
    }

    @Test
    void shouldLeaveRatiosUndefinedWhenAllGamesReachTheLimit() {
        TournamentReport report = new TournamentRunner().run(2, 7026L, 1);
        assertEquals(2, report.incompleteGames());
        assertTrue(report.averageTurns().isEmpty());
        assertTrue(report.winShare(CAUTIOUS).isEmpty());
        assertTrue(report.winShare(AGGRESSIVE).isEmpty());
        assertEquals(Map.of(CAUTIOUS, 0L, AGGRESSIVE, 0L), report.winsByStrategy());
        assertTrue(report.rentRanking().isEmpty());
    }

    @Test
    void shouldUseLongForAccumulatedRent() {
        GameResult game = game(
                Optional.of(CAUTIOUS), 1, Map.of(39, (long) Integer.MAX_VALUE));
        TournamentReport report = TournamentReport.aggregate(List.of(game, game));
        assertEquals(List.of(new TournamentReport.CellIncome(39, 2L * Integer.MAX_VALUE)), report.rentRanking());
        assertEquals(0.0, report.winShare(AGGRESSIVE).orElseThrow(), 0.0001);
    }

    @Test
    void shouldReportRealCompletedGameReproducibly() {
        TournamentRunner runner = new TournamentRunner();
        TournamentReport report = runner.run(1, 7026L, 5000);
        assertEquals(1, report.completedGames());
        assertEquals(Map.of(CAUTIOUS, 1L, AGGRESSIVE, 0L), report.winsByStrategy());
        assertEquals(125.0, report.averageTurns().orElseThrow(), 0.0001);
        assertFalse(report.rentRanking().isEmpty());
        assertEquals(report, runner.run(1, 7026L, 5000));
    }
    private GameResult game(Optional<PurchaseStrategy> winner, long turns, Map<Integer, Long> rentByCell) {
        return new GameResult(1, 7026L, CAUTIOUS, winner, 0, turns, rentByCell);
    }
}
