package uz.learn.k8s.demo.transactional.exception;

/**
 * Deliberately a <b>checked</b> exception (extends {@link Exception}, not
 * {@link RuntimeException}) to demonstrate that Spring's default rollback rule only
 * covers unchecked exceptions — a method throwing this will commit, not roll back,
 * unless {@code @Transactional(rollbackFor = DemoCheckedException.class)} is used.
 * deviation: project convention requires exceptions to extend BusinessException
 * (unchecked); this one is intentionally checked, that distinction is the lesson.
 */
public class DemoCheckedException extends Exception {

    public DemoCheckedException(String message) {
        super(message);
    }
}
