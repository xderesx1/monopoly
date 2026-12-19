package monopoly.command.turn;

import monopoly.command.GameCommand;
import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;
import monopoly.model.card.DeckType;

/**
 * Применяет удержанную карточку освобождения из указанной колоды до броска.
 * @param source исходная колода карточки
 */
public record UseJailCardCommand(DeckType source) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.useJailCard(source);
    }
}
