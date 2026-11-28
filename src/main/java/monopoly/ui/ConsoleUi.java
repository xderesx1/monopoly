package monopoly.ui;

import java.io.PrintStream;

/**
 * Консольное представление приложения.
 */
public class ConsoleUi {
    /**
     * Выводит приветствие приложения.
     *
     * @param output поток для вывода в консоль
     */
    public void run(PrintStream output) {
        output.println("Монополия — учебный проект");
    }
}
