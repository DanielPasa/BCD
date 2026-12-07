import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Part1_Tasks1And3 extends JFrame {
    private static JTextArea textArea;
    private static int[] array = new int[100];
    private static Thread1 th1;
    private static Thread3 th3;

    public Part1_Tasks1And3() {
        setTitle("ЛР 3 — Вариант 1 (Задачи 1 и 3)");
        setSize(650, 450);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        textArea = new JTextArea();
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        add(new JScrollPane(textArea), BorderLayout.CENTER);

        JButton startButton = new JButton("Запустить потоки Th1 и Th3");
        startButton.addActionListener(e -> {
            startButton.setEnabled(false);
            startExecution();
        });
        add(startButton, BorderLayout.SOUTH);
    }

    private static void log(String text) {
        SwingUtilities.invokeLater(() -> textArea.append(text));
    }

    private static void printAnimated(String text) {
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            log(String.valueOf(c));
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        log("\n");
    }

    static class Thread1 extends Thread {
        @Override
        public void run() {
            log("=== Запуск Th1 (Задача 1: суммы четных с начала) ===\n");
            List<Integer> evens = new ArrayList<>();
            for (int num : array) {
                if (num % 2 == 0) {
                    evens.add(num);
                }
            }

            for (int i = 0; i + 1 < evens.size(); i += 2) {
                int a = evens.get(i);
                int b = evens.get(i + 1);
                log("Th1: " + a + " + " + b + " = " + (a + b) + "\n");
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }

            log("Th1 завершил вычисления. Вывод фамилии: ");
            printAnimated("Pasa");
        }
    }

    static class Thread3 extends Thread {
        @Override
        public void run() {
            log("=== Запуск Th3 (Задача 3: интервал [100, 500] с начала) ===\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 100; i <= 500; i++) {
                sb.append(i).append(" ");
                if ((i - 99) % 20 == 0) {
                    sb.append("\n");
                }
            }
            log(sb.toString() + "\n");

            try {
                if (th1 != null) {
                    th1.join();
                }
            } catch (InterruptedException e) {
                e.printStackTrace();
            }

            log("Th3 завершил обход. Вывод дисциплины: ");
            printAnimated("Конкурентное и распределенное программирование");
        }
    }

    private void startExecution() {
        Random rand = new Random();
        StringBuilder arrStr = new StringBuilder("Сгенерированный массив (100 элементов):\n");
        for (int i = 0; i < array.length; i++) {
            array[i] = rand.nextInt(100) + 15;
            arrStr.append(array[i]).append(" ");
            if ((i + 1) % 20 == 0) arrStr.append("\n");
        }
        arrStr.append("\n");
        log(arrStr.toString());

        th1 = new Thread1();
        th3 = new Thread3();

        th1.start();
        th3.start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Part1_Tasks1And3().setVisible(true));
    }
}