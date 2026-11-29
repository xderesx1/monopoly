package monopoly.command;

import monopoly.engine.ActionResult;
import monopoly.engine.GameEngine;

/** Игровое действие, передаваемое движку объектом. */
public interface GameCommand {
    /** Выполняет действие через проверяемые операции движка. */
    ActionResult execute(GameEngine engine);
}
