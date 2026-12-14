public class Consumer implements Runnable {
    private final int consumerIndex;
    private final TaskQueue queue;
    private final SystemStats stats;

    public Consumer(int consumerIndex, TaskQueue queue, SystemStats stats) {
        if (consumerIndex < 0) {
            throw new IllegalArgumentException("consumerIndex não pode ser negativo.");
        }
            
        this.consumerIndex = consumerIndex;
        this.queue = queue;
        this.stats = stats;
    }

    @Override
    public void run() {
        try {
            Task task;
            while ((task = queue.take()) != null) {
                long result = task.process();
                System.out.println("Consumer-" + consumerIndex + " processou " + task + " -> " + result);
                stats.recordProcessed(consumerIndex);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Consumer-" + consumerIndex + " interrompido.");
        }
    }
}