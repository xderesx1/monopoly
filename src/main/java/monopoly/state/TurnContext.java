package monopoly.state;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import monopoly.engine.ActionResult;
import monopoly.engine.GameSnapshot;
import monopoly.engine.InvalidCommandException;
import monopoly.event.GameEvent;
import monopoly.model.Board;
import monopoly.model.Cell;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;

/**
 * Рабочие данные состояний. Движок хранит свой экземпляр приватно и возвращает только снимки.
 * Генератор принадлежит этому контексту и наружу не передаётся.
 */
public final class TurnContext {
    private final Random random;
    private final List<GameEvent> events = new ArrayList<>();
    private GameState game;
    private TurnState state = new AwaitingRollState();
    private DiceRoll lastRoll;
    private int consecutiveDoubles;
    private boolean extraRoll;

    public TurnContext(GameState initialState, long seed) {
        this.game = initialState;
        this.random = new Random(seed);
    }

    public GameState getGame() {
        return game;
    }

    public Player getPlayer() {
        return game.getCurrentPlayer();
    }

    public TurnState getState() {
        return state;
    }

    public Cell getCell() {
        return game.getBoard().getCell(getPlayer().getPosition());
    }

    public void updatePlayer(Player player) {
        game = game.withCurrentPlayer(player);
    }

    public DiceRoll rollDice() {
        lastRoll = new DiceRoll(random.nextInt(6) + 1, random.nextInt(6) + 1);
        addEvent(new GameEvent.DiceRolled(getPlayer().getId(), lastRoll));
        return lastRoll;
    }

    public int getConsecutiveDoubles() {
        return consecutiveDoubles;
    }

    public void setConsecutiveDoubles(int count) {
        consecutiveDoubles = count;
    }

    public boolean hasExtraRoll() {
        return extraRoll;
    }

    public void setExtraRoll(boolean extraRoll) {
        this.extraRoll = extraRoll;
    }

    public void transitionTo(TurnState next) {
        addEvent(new GameEvent.PhaseChanged(state.getPhase(), next.getPhase()));
        state = next;
    }

    public void addEvent(GameEvent event) {
        events.add(event);
    }

    public void changeMoney(int amount, GameEvent.MoneyReason reason) {
        Player player = getPlayer();
        updatePlayer(player.withBalance(Math.addExact(player.getBalance(), amount)));
        addEvent(new GameEvent.MoneyChanged(player.getId(), amount, reason));
    }

    public void movePlayer(int steps) {
        Player player = getPlayer();
        int destination = player.getPosition() + steps;
        updatePlayer(player.withPosition(destination % Board.SIZE));
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), getPlayer().getPosition()));
        if (destination >= Board.SIZE) {
            changeMoney(200, GameEvent.MoneyReason.PASS_GO);
        }
    }

    public void sendToJail(GameEvent.JailReason reason) {
        Player player = getPlayer();
        updatePlayer(player.sentToJail());
        extraRoll = false;
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), 10));
        addEvent(new GameEvent.SentToJail(player.getId(), reason));
    }

    public void releaseFromJail() {
        updatePlayer(getPlayer().releasedFromJail());
        addEvent(new GameEvent.ReleasedFromJail(getPlayer().getId()));
    }

    public void requireNoDebt() {
        if (getPlayer().getBalance() < 0) {
            throw new InvalidCommandException("Сначала необходимо урегулировать долг игрока");
        }
    }

    public void advancePlayer() {
        game = game.nextPlayer();
        consecutiveDoubles = 0;
        extraRoll = false;
        lastRoll = null;
        transitionTo(new AwaitingRollState());
        addEvent(new GameEvent.TurnStarted(getPlayer().getId()));
    }

    public void beginAction() {
        events.clear();
    }

    public GameSnapshot snapshot() {
        return new GameSnapshot(game, state.getPhase(), consecutiveDoubles, Optional.ofNullable(lastRoll));
    }

    public ActionResult result() {
        return new ActionResult(snapshot(), events);
    }
}
