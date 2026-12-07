import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class PCDlab4 {
    public static void main(String[] args) throws InterruptedException {
        final int producersCount = 2;      // X = 2
        final int consumersCount = 3;      // Y = 3
        final int capacity = 8;            // D = 8
        final int targetPerConsumer = 4;   // сколько чисел должен получить каждый потребитель

        SharedWarehouse warehouse = new SharedWarehouse(capacity);

        List<Thread> consumers = new ArrayList<>();
        for (int i = 1; i <= consumersCount; i++) {
            Thread c = new Thread(new NumberConsumer(warehouse, targetPerConsumer), "Потребитель-" + i);
            consumers.add(c);
            c.start();
        }

        List<Thread> producers = new ArrayList<>();
        for (int i = 1; i <= producersCount; i++) {
            Thread p = new Thread(new NumberProducer(warehouse, true, consumers), "Производитель-" + i);
            producers.add(p);
            p.start();
        }

        for (Thread c : consumers) {
            c.join();
        }
        for (Thread p : producers) {
            p.interrupt();
            p.join();
        }

        System.out.println("Вариант 1 завершён: все потребители получили свои числа.");
    }
}

class SharedWarehouse {
    private final List<Integer> storage = new ArrayList<>();
    private final int capacity;
    private boolean closed = false;

    public SharedWarehouse(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void putPair(String producerName, int first, int second) throws InterruptedException {
        while (!closed && storage.size() + 2 > capacity) {
            System.out.println("[СКЛАД ПОЛОН] " + producerName + " ждёт (текущий размер: " + storage.size() + "/" + capacity + ")");
            wait();
        }
        if (closed) {
            return;
        }

        storage.add(first);
        storage.add(second);
        System.out.println(producerName + " положил два числа: " + first + ", " + second
                + " | На складе: " + storage.size() + "/" + capacity + " -> " + storage);
        notifyAll();
    }

    public synchronized Integer takeOne(String consumerName) throws InterruptedException {
        while (storage.isEmpty() && !closed) {
            System.out.println("[СКЛАД ПУСТ] " + consumerName + " ждёт...");
            wait();
        }
        if (storage.isEmpty()) {
            return null;
        }

        int value = storage.remove(storage.size() - 1);
        System.out.println(consumerName + " забрал: " + value
                + (storage.isEmpty() ? " | Склад пуст" : " | Осталось: " + storage.size() + " -> " + storage));
        notifyAll();
        return value;
    }

    public synchronized void closeWarehouse() {
        closed = true;
        notifyAll();
    }
}

class NumberProducer implements Runnable {
    private final SharedWarehouse warehouse;
    private final boolean evenOnly;
    private final List<Thread> consumers;

    public NumberProducer(SharedWarehouse warehouse, boolean evenOnly, List<Thread> consumers) {
        this.warehouse = warehouse;
        this.evenOnly = evenOnly;
        this.consumers = consumers;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted() && hasActiveConsumers()) {
                int a = generateNumber();
                int b = generateNumber();
                warehouse.putPair(Thread.currentThread().getName(), a, b);
                Thread.sleep(ThreadLocalRandom.current().nextInt(0, 101));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            warehouse.closeWarehouse();
        }
    }

    private int generateNumber() {
        int base = ThreadLocalRandom.current().nextInt(1, 21); // 1..20
        return evenOnly ? base * 2 : base * 2 - 1;
    }

    private boolean hasActiveConsumers() {
        for (Thread c : consumers) {
            if (c.isAlive()) {
                return true;
            }
        }
        return false;
    }
}

class NumberConsumer implements Runnable {
    private final SharedWarehouse warehouse;
    private final int quota;

    public NumberConsumer(SharedWarehouse warehouse, int quota) {
        this.warehouse = warehouse;
        this.quota = quota;
    }

    @Override
    public void run() {
        int received = 0;
        try {
            while (received < quota) {
                Integer val = warehouse.takeOne(Thread.currentThread().getName());
                if (val == null) {
                    break;
                }
                received++;
                Thread.sleep(ThreadLocalRandom.current().nextInt(0, 101));
            }
            System.out.println("==> " + Thread.currentThread().getName() + " удовлетворён (" + received + "/" + quota + ")");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
