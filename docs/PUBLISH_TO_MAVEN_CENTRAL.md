# Publish to Maven Central

A release is made with the tools of the maintainer, which set the version in the POM, write the release notes in
`docs/release-notes/`, then commit, push the tag `vX.Y.Z` and create the GitHub release.

## What the tag does

The tag starts `.github/workflows/release.yml`, which:

1. Checks that the tag and the version of the POM are the same
2. Runs all the tests
3. Builds the release artifacts and signs them with GPG
4. Uploads them to the [Central Publishing Portal](https://central.sonatype.com/), which validates and publishes them

A published version can be neither changed nor deleted.

To try the upload without publishing, run the workflow by hand (GitHub → Actions → "Release to Maven Central" →
"Run workflow") with `releaseTag` and `autoPublish = false`, then **Drop** the upload in the
[deployments](https://central.sonatype.com/publishing/deployments) of the portal.

## Check the artifacts on your computer

The `release` profile builds what the release uploads: the JAR, `-sources.jar`, `-javadoc.jar` and the POM. Up to
`package` it neither signs nor uploads:

```bash
./mvnw -P release -DskipTests clean package
ls target/fluent-repo-4j-*.jar
```

