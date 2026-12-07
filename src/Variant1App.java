import javax.swing.*;
import java.awt.*;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import java.util.concurrent.Phaser;
import java.util.concurrent.locks.ReentrantLock;

public class Variant1App extends JFrame {

    private static final int PRODUCERS_COUNT = 2;
    private static final int CONSUMERS_COUNT = 3;
    private static final int TARGET_TOTAL = 40;
    private static final int CAPACITY = 8;

    private final JTextArea logArea = new JTextArea();
    private final JProgressBar storageBar = new JProgressBar(0, CAPACITY);
    private final JLabel statsLabel = new JLabel("Произведено: 0 / " + TARGET_TOTAL + " | Потреблено: 0 / " + TARGET_TOTAL);
    private final JButton startButton = new JButton("Запустить (Вариант 1)");

    public Variant1App() {
        setTitle("ЛР №6 — Вариант 1 (Четные числа, D=8, Z=40)");
        setSize(680, 480);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        JPanel topPanel = new JPanel(new GridLayout(2, 1, 5, 5));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        storageBar.setStringPainted(true);
        storageBar.setString("Склад: 0 / " + CAPACITY);
        statsLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        topPanel.add(statsLabel);
        topPanel.add(storageBar);

        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));

        JPanel bottomPanel = new JPanel();
        startButton.addActionListener(e -> startSimulation());
        bottomPanel.add(startButton);

        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void log(String text) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(text + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void updateUIState(int currentSize, int produced, int consumed) {
        SwingUtilities.invokeLater(() -> {
            storageBar.setValue(currentSize);
            storageBar.setString("Склад: " + currentSize + " / " + CAPACITY);
            statsLabel.setText("Произведено: " + produced + " / " + TARGET_TOTAL + " | Потреблено: " + consumed + " / " + TARGET_TOTAL);
        });
    }

    private void startSimulation() {
        startButton.setEnabled(false);
        logArea.setText("");
        updateUIState(0, 0, 0);

        new Thread(() -> {
            Depot depot = new Depot();
            Phaser phaser = new Phaser(PRODUCERS_COUNT + CONSUMERS_COUNT);

            Thread[] producers = new Thread[PRODUCERS_COUNT];
            Thread[] consumers = new Thread[CONSUMERS_COUNT];

            for (int i = 0; i < PRODUCERS_COUNT; i++) {
                producers[i] = new Producer(depot, phaser, "Производитель-" + (i + 1));
            }
            for (int i = 0; i < CONSUMERS_COUNT; i++) {
                consumers[i] = new Consumer(depot, phaser, "Потребитель-" + (i + 1));
            }

            for (Thread p : producers) p.start();
            for (Thread c : consumers) c.start();

            try {
                for (Thread p : producers) p.join();
                for (Thread c : consumers) c.join();
            } catch (InterruptedException ignored) {}

            log("=== ГОТОВО: произведено и потреблено " + TARGET_TOTAL + " четных чисел ===");
            SwingUtilities.invokeLater(() -> startButton.setEnabled(true));
        }).start();
    }

    class Depot {
        private final Deque<Integer> buffer = new ArrayDeque<>(CAPACITY);
        private final ReentrantLock lock = new ReentrantLock(true);
        private final Random rnd = new Random();
        private int producedTotal = 0;
        private int consumedTotal = 0;
        volatile boolean done = false;

        private Integer generateItem() {
            return (rnd.nextInt(50) + 1) * 2;
        }

        boolean tryProduce(String name) {
            lock.lock();
            try {
                if (producedTotal >= TARGET_TOTAL || buffer.size() == CAPACITY) {
                    return false;
                }
                int value = generateItem();
                buffer.addLast(value);
                producedTotal++;
                int size = buffer.size();

                log(String.format("%-16s положил %-4d | Склад: %d/%d | Всего произв.: %d",
                        name, value, size, CAPACITY, producedTotal));
                updateUIState(size, producedTotal, consumedTotal);

                if (size == CAPACITY) {
                    log(">>> СКЛАД ПОЛОН (" + size + "/" + CAPACITY + ") — переход к потреблению <<<");
                }
                return true;
            } finally {
                lock.unlock();
            }
        }

        boolean tryConsume(String name) {
            lock.lock();
            try {
                if (buffer.isEmpty()) {
                    return false;
                }
                int value = buffer.removeFirst();
                consumedTotal++;
                int size = buffer.size();

                log(String.format("%-16s забрал  %-4d | Склад: %d/%d | Всего потр.:   %d",
                        name, value, size, CAPACITY, consumedTotal));
                updateUIState(size, producedTotal, consumedTotal);

                if (size == 0) {
                    log("<<< СКЛАД ПУСТ (0/" + CAPACITY + ") — переход к производству >>>");
                }
                if (consumedTotal >= TARGET_TOTAL && size == 0) {
                    done = true;
                }
                return true;
            } finally {
                lock.unlock();
            }
        }
    }

    static class Producer extends Thread {
        private final Depot depot;
        private final Phaser phaser;

        Producer(Depot depot, Phaser phaser, String name) {
            super(name);
            this.depot = depot;
            this.phaser = phaser;
        }

        @Override
        public void run() {
            try {
                while (!depot.done) {
                    if (phaser.getPhase() % 2 == 0) {
                        while (!depot.done && depot.tryProduce(getName())) {
                            Thread.sleep(60);
                        }
                    }
                    phaser.arriveAndAwaitAdvance();
                }
            } catch (InterruptedException ignored) {
            } finally {
                try { phaser.arriveAndDeregister(); } catch (IllegalStateException ignored) {}
            }
        }
    }

    static class Consumer extends Thread {
        private final Depot depot;
        private final Phaser phaser;

        Consumer(Depot depot, Phaser phaser, String name) {
            super(name);
            this.depot = depot;
            this.phaser = phaser;
        }

        @Override
        public void run() {
            try {
                while (!depot.done) {
                    if (phaser.getPhase() % 2 == 1) {
                        while (!depot.done && depot.tryConsume(getName())) {
                            Thread.sleep(80);
                        }
                    }
                    phaser.arriveAndAwaitAdvance();
                }
            } catch (InterruptedException ignored) {
            } finally {
                try { phaser.arriveAndDeregister(); } catch (IllegalStateException ignored) {}
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Variant1App().setVisible(true));
    }
}