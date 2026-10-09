package com.jobskill.job.support;

import com.jobskill.job.service.JobPostingsChangedEvent;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.event.EventListener;

/**
 * Makes a job write fail at its very last step, after the company, the posting and the skill links
 * have already been sent to MySQL. That is the situation a transaction exists for, and it cannot be
 * provoked through the API alone because invalid requests are rejected before the first INSERT.
 *
 * <p>Works because a plain {@code @EventListener} runs synchronously inside the transaction that
 * publishes {@link JobPostingsChangedEvent}.
 */
@TestComponent
public class JobChangeFailureInjector {

    private final AtomicBoolean armed = new AtomicBoolean();

    /** The next create or update fails once; later ones are unaffected. */
    public void failNextJobChange() {
        armed.set(true);
    }

    public void disarm() {
        armed.set(false);
    }

    @EventListener
    public void onJobPostingsChanged(JobPostingsChangedEvent event) {
        if (armed.compareAndSet(true, false)) {
            throw new IllegalStateException("Injected failure at the end of a job write (expected in tests)");
        }
    }
}
