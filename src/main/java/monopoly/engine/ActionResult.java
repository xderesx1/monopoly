package monopoly.engine;

import java.util.List;
import monopoly.event.GameEvent;

/** Снимок после команды и события только этой команды в порядке возникновения. */
public record ActionResult(GameSnapshot snapshot, List<GameEvent> events) {
    public ActionResult {
        events = List.copyOf(events);
    }
}
