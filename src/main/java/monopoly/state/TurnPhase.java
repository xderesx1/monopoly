package monopoly.state;

/** Названия фаз для отображения снимка партии. Разрешения определяют классы состояний. */
public enum TurnPhase {
    AWAITING_ROLL, RESOLVING_CELL, AWAITING_DECISION, TURN_END, AWAITING_PURCHASE, AWAITING_AUCTION, DEBT, MORTGAGE_INHERITANCE, GAME_OVER
}
