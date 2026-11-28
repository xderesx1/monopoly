package monopoly;

import monopoly.ui.ConsoleUi;

/**
 * Точка входа консольного приложения.
 */
public class Main {
    /**
     * Запускает консольный интерфейс.
     *
     * @param args аргументы командной строки, пока не используются
     */
    public static void main(String[] args) {
        new ConsoleUi().run(System.out);
    }
}
