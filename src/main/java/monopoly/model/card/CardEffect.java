package monopoly.model.card;

/** Эффекты карточек с поведением в константах перечисления. */
public enum CardEffect {
    /** Получение денег из банка. */
    RECEIVE {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.receiveCardMoney(card.getValue());
        }
    },
    /** Платёж банку. */
    PAY_BANK {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.payCardMoney(card.getValue());
        }
    },
    /** Обычное продвижение к указанной клетке. */
    ADVANCE {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.advanceByCard(card.getValue());
        }
    },
    /** Движение назад. */
    RETREAT {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.retreatByCard(card.getValue());
        }
    },
    /** Отправление в тюрьму. */
    JAIL {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.jailByCard();
        }
    },
    /** Сохранение карточки освобождения. */
    KEEP_JAIL_CARD {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.keepJailCard(card);
        }
    },
    /** Выплаты остальным игрокам. */
    PAY_EACH {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.payEachByCard(card.getValue());
        }
    },
    /** Получение денег от остальных игроков. */
    COLLECT_EACH {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.collectEachByCard(card.getValue());
        }
    },
    /** Оплата ремонта домов и отелей. */
    REPAIRS {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.repairByCard(card.getValue(), card.getHotelFee());
        }
    },
    /** Ближайшая дорога. */
    NEAREST_RAILROAD {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.nearestRailroadByCard();
        }
    },
    /** Ближайшее предприятие. */
    NEAREST_UTILITY {
        @Override
        public void apply(CardEffectTarget target, Card card) {
            target.nearestUtilityByCard();
        }
    };

    /**
     * Применяет поведение карточки через контракт механики.
     * @param target получатель игровых операций
     * @param card применяемая карточка с параметрами
     */
    public abstract void apply(CardEffectTarget target, Card card);
}
