package ch.lazymaple.f4j.repo.testsupport.fragment.mixed;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Repository with both an aware (DSL-powered) and a non-aware (plain) custom fragment.
 * Proves both fragment types coexist on a single repository.
 */
public interface MixedUserRepository extends CrudRepository<User, Long>, MixedAwareQueries, MixedPlainQueries {}
