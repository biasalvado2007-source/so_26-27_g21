import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

public class TaskQueue {
    private final Task[] buffer;
    private final int capacity;

    private int head = 0;
    private int tail = 0;
    private int count = 0;
    private boolean producersFinished = false;

    private final Lock lock = new ReentrantLock();
    private final Condition notFull = lock.newCondition();
    private final Condition notEmpty = lock.newCondition();

    public TaskQueue(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("A capacidade da fila deve ser superior a 0.");
        }
        this.capacity = capacity;
        this.buffer = new Task[capacity];
    }

    public void put(Task task) throws InterruptedException {
        if (task == null) {
            throw new IllegalArgumentException("A tarefa não pode ser null.");
        }

        lock.lock();
        try {
            while (count == capacity && !producersFinished) {
                notFull.await();
            }

            if (producersFinished) {
                throw new IllegalStateException("Não é possível inserir tarefas após o fecho da produção.");
            }

            buffer[tail] = task;
            tail = (tail + 1) % capacity;
            count++;

            notEmpty.signal();
        } finally {
            lock.unlock();
        }
    }

    public Task take() throws InterruptedException {
        lock.lock();
        try {
            while (count == 0 && !producersFinished) {
                notEmpty.await();
            }

            if (count == 0 && producersFinished) {
                return null;
            }

            Task task = buffer[head];
            buffer[head] = null;
            head = (head + 1) % capacity;
            count--;

            notFull.signal();
            return task;
        } finally {
            lock.unlock();
        }
    }

    public void setProducersFinished() {
        lock.lock();
        try {
            producersFinished = true;
            notEmpty.signalAll();
        } finally {
            lock.unlock();
        }
    }

    public int getCapacity() {
        return capacity;
    }
}
