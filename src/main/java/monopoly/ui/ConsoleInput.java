package monopoly.ui;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** Построчное чтение и повторный запрос некорректного ввода. */
final class ConsoleInput {
    private final Scanner scanner;
    private final PrintStream output;

    ConsoleInput(InputStream input, PrintStream output) {
        // Поток принадлежит вызывающему коду, поэтому Scanner его не закрывает.
        this.scanner = new Scanner(input, StandardCharsets.UTF_8);
        this.output = output;
    }

    String line(String prompt) {
        output.print(prompt);
        output.flush();
        if (!scanner.hasNextLine()) {
            throw new EndOfInputException();
        }
        return scanner.nextLine().strip();
    }

    int integer(String prompt, int minimum, int maximum) {
        while (true) {
            try {
                int value = Integer.parseInt(line(prompt));
                if (value >= minimum && value <= maximum) {
                    return value;
                }
            } catch (NumberFormatException exception) {
                // Сообщение и следующий запрос одинаковы для текста и числа вне диапазона.
            }
            output.println("Введите целое число от " + minimum + " до " + maximum + ".");
        }
    }

    long seed() {
        while (true) {
            try {
                return Long.parseLong(line("Seed (целое число типа long) — "));
            } catch (NumberFormatException exception) {
                output.println("Seed должен быть целым числом от " + Long.MIN_VALUE + " до " + Long.MAX_VALUE + ".");
            }
        }
    }

    String name(int number) {
        while (true) {
            String value = line("Имя игрока " + number + " — ");
            if (!value.isBlank()) {
                return value;
            }
            output.println("Имя не должно быть пустым.");
        }
    }

    /** Завершение входного потока возвращает управление верхнему уровню приложения. */
    static final class EndOfInputException extends RuntimeException { }
}
