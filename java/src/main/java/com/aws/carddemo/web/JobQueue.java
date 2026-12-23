package com.aws.carddemo.web;

import com.aws.carddemo.cics.FileControl;
import com.aws.carddemo.db.JobRunner;
import jakarta.annotation.PreDestroy;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The internal reader: runs the TRANREPT job that CORPT00C writes to it, one job at a time. */
@Component
class JobQueue {

    private static final Logger LOG = LoggerFactory.getLogger(JobQueue.class);

    private final JobRunner runner;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("batch-jobs").factory());

    JobQueue(JobRunner runner) {
        this.runner = runner;
    }

    void submit(List<String> jcl) {
        String dates = jcl.get(jcl.indexOf("//STEP10R.DATEPARM DD *") + 1);
        try {
            runner.submit("TRANREPT", dates.replace(' ', ','));
        } catch (SQLException e) {
            throw new FileControl.IoError(e.getMessage(), e);
        }
        worker.execute(this::runSubmitted);
    }

    /** Jobs submitted before the last shutdown. */
    @EventListener(ApplicationReadyEvent.class)
    void start() {
        worker.execute(this::runSubmitted);
    }

    private void runSubmitted() {
        boolean more = true;
        while (more) {
            try {
                more = runner.runNextSubmitted();
            } catch (SQLException e) {
                LOG.error("The job queue cannot be read", e);
                return;
            } catch (RuntimeException e) {
                LOG.error("A job failed; its entry in batch_job has the reason", e);
            }
        }
    }

    @PreDestroy
    void stop() {
        worker.close();
    }
}
