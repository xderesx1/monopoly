package monopoly.simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import monopoly.bot.BotStrategy;
import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.state.TurnPhase;

/** Проводит одну партию по решениям ботов через обычный игровой движок. */
public final class SimulationRunner {
    /**
     * Запускает новую партию; порядок ходов задаётся списком игроков.
     * @param players участники в порядке ходов
     * @param strategies одна стратегия для каждого ID участника
     * @param seed начальное значение генератора партии
     * @param commandLimit максимальное число выполняемых команд
     * @return итоговый снимок, решения и события в порядке выполнения
     * @throws IllegalArgumentException если лимит или набор участников и стратегий недопустим
     */
    public SimulationResult run(List<Player> players, Map<String, ? extends BotStrategy> strategies,
                                long seed, int commandLimit) {
        if (commandLimit <= 0) {
            throw new IllegalArgumentException("Лимит команд должен быть положительным");
        }
        GameEngine engine = new GameEngine(players, seed);
        GameSnapshot snapshot = engine.getSnapshot();
        Map<String, ? extends BotStrategy> bots = Map.copyOf(strategies);
        List<Player> participants = snapshot.game().getPlayers();
        if (bots.size() != participants.size() || participants.stream().anyMatch(player -> !bots.containsKey(player.getId()))) {
            throw new IllegalArgumentException("Для каждого участника нужна ровно одна стратегия");
        }

        List<SimulationResult.Decision> decisions = new ArrayList<>();
        List<GameEvent> events = new ArrayList<>();
        while (snapshot.phase() != TurnPhase.GAME_OVER && decisions.size() < commandLimit) {
            String actorId = decisionMaker(snapshot);
            GameCommand command = Objects.requireNonNull(bots.get(actorId).chooseCommand(snapshot, actorId),
                    "Стратегия должна вернуть команду");
            ActionResult result = engine.execute(command);
            decisions.add(new SimulationResult.Decision(actorId, snapshot.phase(), command));
            events.addAll(result.events());
            snapshot = result.snapshot();
        }
        return new SimulationResult(seed, snapshot, decisions, events);
    }

    private String decisionMaker(GameSnapshot snapshot) {
        return switch (snapshot.phase()) {
            case AWAITING_AUCTION -> nextBidder(snapshot.auction().orElseThrow());
            case DEBT -> snapshot.debt().orElseThrow().debtorId();
            case MORTGAGE_INHERITANCE -> snapshot.mortgageInheritance().orElseThrow().ownerId();
            case AWAITING_ROLL, AWAITING_PURCHASE, TURN_END -> snapshot.game().getCurrentPlayer().getId();
            case RESOLVING_CELL, GAME_OVER -> throw new IllegalStateException("Нет решения бота в фазе " + snapshot.phase());
        };
    }

    private String nextBidder(Auction auction) {
        String leader = auction.getHighestBid().map(AuctionBid::playerId).orElse(null);
        return auction.getActiveParticipants().stream()
                .filter(id -> !id.equals(leader))
                .findFirst().orElseThrow(() -> new IllegalStateException("Нет участника для решения на аукционе"));
    }
}
