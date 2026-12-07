import java.util.Map;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class PCDlab5 {

    private static final int PRODUCERS = 2;
    private static final int CONSUMERS = 3;
    private static final int CONSUMER_TARGET = 11;
    private static final int WAREHOUSE_CAPACITY = 8;
    private static final int BATCH_SIZE = 2;
    private static final int TOTAL_TARGET = CONSUMERS * CONSUMER_TARGET;

    public static void main(String[] args) {
        new WarehouseSimulation(
                PRODUCERS,
                CONSUMERS,
                CONSUMER_TARGET,
                WAREHOUSE_CAPACITY,
                BATCH_SIZE,
                ItemType.EVEN
        ).run();
    }

    enum ItemType {
        EVEN, ODD
    }

    static class WarehouseSimulation {
        private final int producerCount;
        private final int consumerCount;
        private final int consumerTarget;
        private final int batchSize;
        private final int totalTarget;
        private final BlockingQueue<Integer> warehouse;
        private final AtomicInteger producedCount = new AtomicInteger(0);
        private final AtomicInteger consumedCount = new AtomicInteger(0);
        private final Map<Integer, AtomicInteger> perConsumerCount = new ConcurrentHashMap<>();
        private final Random random = new Random();

        WarehouseSimulation(int producerCount, int consumerCount, int consumerTarget,
                            int capacity, int batchSize, ItemType itemType) {
            this.producerCount = producerCount;
            this.consumerCount = consumerCount;
            this.consumerTarget = consumerTarget;
            this.batchSize = batchSize;
            this.totalTarget = consumerCount * consumerTarget;
            this.warehouse = new ArrayBlockingQueue<>(capacity);
            this.itemType = itemType;
            for (int i = 1; i <= consumerCount; i++) {
                perConsumerCount.put(i, new AtomicInteger(0));
            }
        }

        private final ItemType itemType;

        private int nextItem() {
            int base = random.nextInt(50) * 2;
            return itemType == ItemType.EVEN ? base : base + 1;
        }

        void run() {
            ExecutorService pool = Executors.newFixedThreadPool(producerCount + consumerCount);

            for (int i = 1; i <= producerCount; i++) {
                final int id = i;
                pool.execute(() -> produceLoop(id));
            }
            for (int i = 1; i <= consumerCount; i++) {
                final int id = i;
                pool.execute(() -> consumeLoop(id));
            }

            pool.shutdown();
            try {
                if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
                    pool.shutdownNow();
                }
            } catch (InterruptedException e) {
                pool.shutdownNow();
                Thread.currentThread().interrupt();
            }

            printSummary();
        }

        private void produceLoop(int producerId) {
            try {
                while (true) {
                    for (int k = 0; k < batchSize; k++) {
                        int currentProduced = producedCount.get();
                        if (currentProduced >= totalTarget) {
                            return;
                        }
                        if (warehouse.remainingCapacity() == 0) {
                            System.out.println("[Производитель " + producerId + "] Склад полон, ожидание...");
                        }
                        int item = nextItem();
                        warehouse.put(item);
                        int updated = producedCount.incrementAndGet();
                        if (updated > totalTarget) {
                            // На случай редкой гонки на последней единице квоты
                            producedCount.decrementAndGet();
                            return;
                        }
                        System.out.println("[Производитель " + producerId + "] произвел: " + item
                                + " | Всего произведено: " + updated + "/" + totalTarget
                                + " | На складе: " + warehouse.size());
                    }
                    Thread.sleep(50);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void consumeLoop(int consumerId) {
            try {
                AtomicInteger personalCounter = perConsumerCount.get(consumerId);
                while (personalCounter.get() < consumerTarget) {
                    if (warehouse.isEmpty()) {
                        System.out.println("[Потребитель " + consumerId + "] Склад пуст, ожидание...");
                    }
                    int item = warehouse.take();
                    int personal = personalCounter.incrementAndGet();
                    int total = consumedCount.incrementAndGet();
                    System.out.println("[Потребитель " + consumerId + "] потребил: " + item
                            + " | Удовлетворенность: " + personal + "/" + consumerTarget
                            + " | Всего потреблено: " + total + "/" + totalTarget
                            + " | На складе: " + warehouse.size());
                    Thread.sleep(70);
                }
                System.out.println("[Потребитель " + consumerId + "] получил все " + consumerTarget + " объектов.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        private void printSummary() {
            System.out.println("\n=== ИТОГОВЫЙ ОТЧЕТ ===");
            System.out.println("Произведено: " + producedCount.get());
            System.out.println("Потреблено: " + consumedCount.get());
            perConsumerCount.forEach((id, cnt) ->
                    System.out.println("Потребитель " + id + ": " + cnt.get() + " шт."));
        }
    }
}
