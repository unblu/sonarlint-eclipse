/*
 * SonarLint for Eclipse
 * Copyright (C) SonarSource Sàrl
 * sonarlint@sonarsource.com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package org.sonarlint.eclipse.ui.internal.job;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.eclipse.core.runtime.jobs.IJobChangeEvent;
import org.eclipse.core.runtime.jobs.IJobChangeListener;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.jobs.JobChangeAdapter;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.sonarsource.sonarlint.core.rpc.protocol.client.progress.ProgressUpdateNotification;
import org.sonarsource.sonarlint.core.rpc.protocol.client.progress.StartProgressParams;

import static org.assertj.core.api.Assertions.assertThat;

public class BackendProgressJobSchedulerTest {
  private static final String TITLE = "BackendProgressJobSchedulerTest";

  private final List<Job> running = new CopyOnWriteArrayList<>();
  private final CountDownLatch started = new CountDownLatch(1);
  private final CountDownLatch done = new CountDownLatch(1);
  private final IJobChangeListener listener = new JobChangeAdapter() {
    @Override
    public void running(IJobChangeEvent event) {
      if (TITLE.equals(event.getJob().getName())) {
        running.add(event.getJob());
        started.countDown();
      }
    }

    @Override
    public void done(IJobChangeEvent event) {
      if (TITLE.equals(event.getJob().getName())) {
        done.countDown();
      }
    }
  };

  @Before
  public void addListener() {
    Job.getJobManager().addJobChangeListener(listener);
  }

  @After
  public void removeListener() {
    Job.getJobManager().removeJobChangeListener(listener);
  }

  @Test
  public void waits_for_the_backend_instead_of_running_in_a_loop() throws InterruptedException {
    var scheduler = BackendProgressJobScheduler.get();
    scheduler.startProgress(new StartProgressParams("waits", null, TITLE, null, false, false));
    assertThat(started.await(10, TimeUnit.SECONDS)).isTrue();

    scheduler.update("waits", new ProgressUpdateNotification("Half way", 50));

    var thread = running.get(0).getThread();
    var deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    while (thread.getState() != Thread.State.WAITING && System.nanoTime() < deadline) {
      Thread.sleep(10);
    }
    assertThat(thread.getState()).isEqualTo(Thread.State.WAITING);
    assertThat(done.getCount()).isEqualTo(1);

    scheduler.complete("waits");
    assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
  }

  @Test
  public void ends_when_completed_right_after_the_start() throws InterruptedException {
    var scheduler = BackendProgressJobScheduler.get();

    scheduler.startProgress(new StartProgressParams("ends", null, TITLE, null, false, false));
    scheduler.complete("ends");

    assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
  }
}
