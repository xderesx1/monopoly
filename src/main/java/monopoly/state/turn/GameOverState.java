package monopoly.state.turn;

import monopoly.state.TurnPhase;
import monopoly.state.TurnState;

/** Завершённая партия. Все игровые действия запрещены общим контрактом состояний. */
public final class GameOverState implements TurnState {
    @Override
    public TurnPhase getPhase() {
        return TurnPhase.GAME_OVER;
    }
}
