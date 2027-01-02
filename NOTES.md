# Notes

What is still to do. A point that is done is deleted.

## Before releasing 2.0.0

- Derived queries, to fix on the branch `fix/derived-queries`. A method does what its name says, as in Spring Data, or
  the application does not start and says why. Each fix has its tests, and a final check goes through all the keywords
  of Spring Data.
  - Deletes: `deleteFirstBy...` and `deleteTop...By...` delete every matching row, and a delete that returns a list
    returns `null`.
  - Conditions: `%` and `_` in `Containing`, `StartingWith` and `EndingWith` are wildcards; a `null` argument throws
    `NullPointerException`; `IgnoreCase` is ignored with `In`; `OrderBy` uses the property name, not the column.
  - Limits and slices: `Limit` is ignored, and so is `Top` with a `Pageable`; `Slice.hasNext()` is always `false`.
  - Single results: a query that finds two rows returns the first one, instead of throwing
    `IncorrectResultSizeDataAccessException`.
  - Unsupported: projections and `ScrollPosition` must be rejected at startup.
- Writes of default and functional repositories: `save`, `saveAll` and the deletes are not transactional, so an error
  halfway leaves rows written. With functional repositories an error must stay a `Failure`.
- Maven Central token: `CENTRAL_TOKEN_USERNAME` and `CENTRAL_TOKEN_PASSWORD` hold the token of the new account since
  2 January 2027, not tried yet. Once the coordinates are `ch.lazymaple.f4j`, run `release.yml` by hand with
  `autoPublish = false`, then **Drop** the upload on the portal.
- Signing key: `GPG_PRIVATE_KEY` and `GPG_PASSPHRASE` still hold the old key. Set them with the local key
  `8015EE5806179660D551C4A751ED9B84F9F15D57`, as in `docs/signing-key.md` of `fluent-devkit-4j`.
- Maven relocation: publish a relocation POM `io.github.auspis:fluent-repo-4j`, version 2.0.0, that points to
  `ch.lazymaple.f4j:fluent-repo-4j`. The old namespace belongs to the old Maven Central account: publishing it needs the
  token of that account, which is no longer in the secrets of GitHub.

## After merging main-v2 into main

- Remove `main-v2` from the triggers of `.github/workflows/ci.yml` and the "Integration branch of 2.0.0" section of
  `AGENTS.md`, then delete the branch.

## Future developments

- Drop Spring Boot 3.5: the version in the matrix of `ci.yml`, the compatibility table of the README and the Spring Boot 3
  class name in `FluentRepositoriesAutoConfiguration`.

