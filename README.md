# SonarQube for IDE: Eclipse, patched by Unblu

This is an unofficial fork of [SonarSource/sonarlint-eclipse](https://github.com/SonarSource/sonarlint-eclipse), which Unblu uses for its own developers.
SonarSource doesn't support it. If you aren't at Unblu, use the [original](https://docs.sonarsource.com/sonarqube-for-eclipse/).

## Why it exists

In a workspace with several hundred projects in one Git repository, the job "Synchronizing projects..." of the original used two CPU cores for more than 40 minutes after every start of Eclipse.
With this fork it takes less than half a minute.

## What is different

The fork is based on 13.6.0.95291.

- The job that shows the progress of the backend waits for the next update instead of reporting in a loop.
- All projects of a Git repository share one opened repository and the matched branch. The branch is only matched again when HEAD, the branches on the server, or their local counterparts change.
- [SLE-1712](https://github.com/SonarSource/sonarlint-eclipse/commit/db6da8918), a fix that SonarSource made after 13.6.0, is included.
- The Java analyzer isn't included. Projects connected to a SonarQube server use the analyzer of the server.
- Only the plug-ins `org.sonarlint.eclipse.core` and `org.sonarlint.eclipse.ui` are built here. All others come unchanged from the update site of SonarSource, which this update site refers to.

## Installing

Every version has its own update site, which never changes. It is the download address of the GitHub release:

```
https://github.com/unblu/sonarlint-eclipse/releases/download/13.6.0.95291-unblu-03/
```

## Branches and versions

- `master` is a copy of `master` of the original. Nothing is committed there.
- `develop` is the default branch. It holds the changes of Unblu on top of a release of the original.

Versions are named `<version of the original>-unblu-<two digits>`. Eclipse compares the last part as text, so the leading zero is needed.

The workflows of SonarSource only run on their own infrastructure, so `develop` doesn't contain them. Disable them for `master` under **Actions**.

## Building

You need Maven 3.9, Java 17 to run it, and a [toolchain](https://maven.apache.org/guides/mini/guide-using-toolchains.html) with the ID `JavaSE-11`.

```
mvn verify -DforceContextQualifier=95291-unblu-03
```

The update site is then in `org.sonarlint.eclipse.site/target/repository`.
On Windows, `JavaRuntimeUtilsTest.detects_java_executable_on_unix` fails, as it does in the original.

## Releasing

1. Merge the change into `develop`.
2. Push a tag with the next version, for example `13.6.0.95291-unblu-04`.

The workflow [`unblu.yml`](.github/workflows/unblu.yml) then builds and tests that version, and creates the GitHub release with its update site.

## Updating to a new release of SonarSource

1. Merge the release tag of the original into `develop`, for example `git fetch upstream tag 13.7.0.<build> --no-tags`.
2. Check whether SonarSource fixed the problems. A change that is no longer needed can go.
3. Set the new version in `target-platforms/latest-java-11_e424.target`, `org.sonarlint.eclipse.site/category.xml`, and this file.
4. Test it in Eclipse, then release it.

## License

[LGPL 3](LICENSE.txt), as the original. SonarQube is a trademark of SonarSource.
