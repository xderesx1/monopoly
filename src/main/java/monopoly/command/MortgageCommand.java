package monopoly.command;

import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/**
 * Закладывает свою недвижимость.
 * @param propertyIndex индекс недвижимости
 */
public record MortgageCommand(int propertyIndex) implements GameCommand {
    @Override
    public ActionResult execute(GameEngine engine) {
        return engine.mortgage(propertyIndex);
    }
}
