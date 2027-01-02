package ch.lazymaple.f4j.repo.testsupport.fragment.nonaware;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Test repository with a non-aware custom fragment.
 * Verifies that repositories with fragments that don't implement
 * {@link ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware}
 * still bootstrap and work correctly.
 */
public interface PlainUserRepository extends CrudRepository<User, Long>, PlainQueries {}
