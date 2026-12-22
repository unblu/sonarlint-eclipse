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
package org.sonarlint.eclipse.core.internal.vcs;

import java.io.File;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.core.resources.IResource;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.sonarlint.eclipse.core.resource.ISonarLintProject;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.events.ListenerHandle;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.CommitBuilder;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.Constants;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.ObjectId;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.PersonIdent;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.Repository;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.RepositoryBuilder;
import org.sonarsource.sonarlint.shaded.org.eclipse.jgit.lib.TreeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class JGitFacadeTest {
  private static final Set<String> SERVER_BRANCHES = Set.of("main", "release", "only-on-server");

  @Rule
  public TemporaryFolder temporaryFolder = new TemporaryFolder();

  private final JGitFacade facade = new JGitFacade();
  private final AtomicInteger refsChangedEvents = new AtomicInteger();
  private Repository repository;
  private ListenerHandle eventCounter;
  private ObjectId release;
  private ObjectId main;

  @Before
  public void createRepository() throws IOException {
    repository = new RepositoryBuilder().setWorkTree(temporaryFolder.getRoot()).build();
    repository.create();
    release = commit(null);
    main = commit(commit(release));
    updateBranch("release", release);
    updateBranch("main", main);
    updateBranch("feature", commit(main));
    checkOut("feature");
    eventCounter = Repository.getGlobalListenerList().addRefsChangedListener(event -> refsChangedEvents.incrementAndGet());
  }

  @After
  public void closeRepository() {
    eventCounter.remove();
    repository.close();
  }

  @Test
  public void projects_of_a_repository_share_the_match() throws IOException {
    assertThat(match("project1")).isEqualTo("main");

    refsChangedEvents.set(0);
    assertThat(match("project2")).isEqualTo("main");
    assertThat(match("project3")).isEqualTo("main");

    assertThat(refsChangedEvents).hasValue(0);
  }

  @Test
  public void matches_again_after_checking_out_another_branch() throws IOException {
    assertThat(match("project")).isEqualTo("main");

    checkOut("release");

    assertThat(match("project")).isEqualTo("release");
  }

  @Test
  public void matches_again_after_a_candidate_branch_moved() throws IOException {
    assertThat(match("project")).isEqualTo("main");

    updateBranch("release", repository.resolve("feature"));

    assertThat(match("project")).isEqualTo("release");
  }

  @Test
  public void matches_again_for_other_server_branches() throws IOException {
    var project = project("project");
    assertThat(facade.electBestMatchingBranch(project, SERVER_BRANCHES, "main")).isEqualTo("main");

    assertThat(facade.electBestMatchingBranch(project, Set.of("release"), "main")).isEqualTo("release");
  }

  @Test
  public void notices_a_new_commit() throws IOException {
    var project = project("project");
    var before = facade.getCurrentCommitRef(project);

    updateBranch("feature", commit(repository.resolve("feature")));

    assertThat(facade.getCurrentCommitRef(project)).isNotNull().isNotEqualTo(before);
  }

  private String match(String projectName) throws IOException {
    return facade.electBestMatchingBranch(project(projectName), SERVER_BRANCHES, "main");
  }

  private ISonarLintProject project(String name) {
    var directory = new File(temporaryFolder.getRoot(), name);
    directory.mkdir();
    var resource = mock(IResource.class);
    when(resource.getLocationURI()).thenReturn(directory.toURI());
    var project = mock(ISonarLintProject.class);
    when(project.getResource()).thenReturn(resource);
    return project;
  }

  private ObjectId commit(ObjectId parent) throws IOException {
    try (var inserter = repository.newObjectInserter()) {
      var commit = new CommitBuilder();
      commit.setTreeId(inserter.insert(new TreeFormatter()));
      if (parent != null) {
        commit.setParentId(parent);
      }
      commit.setAuthor(new PersonIdent("Test", "test@example.org"));
      commit.setCommitter(commit.getAuthor());
      commit.setMessage("Test");
      var id = inserter.insert(commit);
      inserter.flush();
      return id;
    }
  }

  private void updateBranch(String name, ObjectId commit) throws IOException {
    var update = repository.updateRef(Constants.R_HEADS + name);
    update.setNewObjectId(commit);
    update.forceUpdate();
  }

  private void checkOut(String branch) throws IOException {
    repository.updateRef(Constants.HEAD).link(Constants.R_HEADS + branch);
  }
}
