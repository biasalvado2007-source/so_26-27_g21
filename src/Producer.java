import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

public class Producer implements Runnable {
    private final int producerId;
    private final int tasksToProduce;
    private final TaskQueue queue;
    private final SystemStats stats;
    private final AtomicInteger idGenerator;

    public Producer(int producerId, int tasksToProduce, TaskQueue queue, SystemStats stats, AtomicInteger idGenerator) {
        if (producerId < 0) {
            throw new IllegalArgumentException("producerId não pode ser negativo.");
        }
        if (tasksToProduce < 0) {
            throw new IllegalArgumentException("tasksToProduce não pode ser negativo.");
        }
        
        this.producerId = producerId;
        this.tasksToProduce = tasksToProduce;
        this.queue = queue;
        this.stats = stats;
        this.idGenerator = idGenerator;
    }

    @Override
    public void run() {
        try {
            for (int i = 0; i < tasksToProduce; i++) {
                int id = idGenerator.getAndIncrement();
                int value = ThreadLocalRandom.current().nextInt(1, 51);
                Task task = new Task(id, value);
                queue.put(task);
                stats.recordProduced();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Producer-" + producerId + " interrompido.");
        }
    }
}