package monopoly.engine;

import java.util.EnumMap;
import java.util.Map;
import monopoly.event.GameEvent;
import monopoly.model.Cell;
import monopoly.model.CellType;
import monopoly.model.TaxCell;
import monopoly.state.TurnContext;

/** Обработчики клеток с поведением в константах перечисления. */
public enum LandingAction {
    REST {
        @Override
        public void apply(TurnContext context, Cell cell) {
            // Старт, посещение тюрьмы и парковка не требуют дополнительного эффекта.
        }
    },
    TAX {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.changeMoney(-((TaxCell) cell).getAmount(), GameEvent.MoneyReason.TAX);
        }
    },
    GO_TO_JAIL {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.sendToJail(GameEvent.JailReason.GO_TO_JAIL_CELL);
        }
    },
    DECISION {
        @Override
        public void apply(TurnContext context, Cell cell) {
            context.addEvent(new GameEvent.RulePending(context.getPlayer().getId(), cell.getType()));
        }

        @Override
        public boolean requiresDecision() {
            return true;
        }
    };

    private static final Map<CellType, LandingAction> ACTIONS = new EnumMap<>(CellType.class);

    static {
        ACTIONS.put(CellType.TAX, TAX);
        ACTIONS.put(CellType.GO_TO_JAIL, GO_TO_JAIL);
        ACTIONS.put(CellType.STREET, DECISION);
        ACTIONS.put(CellType.RAILROAD, DECISION);
        ACTIONS.put(CellType.UTILITY, DECISION);
        ACTIONS.put(CellType.CHANCE, DECISION);
        ACTIONS.put(CellType.COMMUNITY_CHEST, DECISION);
    }

    public static LandingAction forType(CellType type) {
        return ACTIONS.getOrDefault(type, REST);
    }

    public abstract void apply(TurnContext context, Cell cell);

    public boolean requiresDecision() {
        return false;
    }
}
